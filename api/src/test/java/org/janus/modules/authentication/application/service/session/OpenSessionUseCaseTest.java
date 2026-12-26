package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.event.Event;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.application.service.watch.UnusualLogins;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.event.SessionEnded;
import org.janus.modules.authentication.domain.event.SessionStarted;
import org.janus.modules.authentication.domain.event.UnusualLogin;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.domain.session.LoginOddity;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.device.application.dto.RecognizedDevice;
import org.janus.modules.device.domain.recognition.DeviceState;
import org.janus.modules.device.port.in.IRecognizeDeviceUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IRecordLoginUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.LoginProperties;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("OpenSessionUseCase")
class OpenSessionUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final Set<AuthenticationMethod> METHODS = Set.of(AuthenticationMethod.PASSWORD);
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final UUID OLDEST = UUID.randomUUID();
    private static final RecognizedDevice DEVICE =
            new RecognizedDevice(UUID.randomUUID(), "device-token", DeviceState.NEW, false);

    @Mock
    SessionRepository sessions;

    @Mock
    IRecognizeDeviceUseCase devices;

    @Spy
    SessionProperties properties = ConfigMappings.of(SessionProperties.class, Map.of());

    @Spy
    LoginProperties loginProperties = ConfigMappings.of(LoginProperties.class, Map.of());

    @Spy
    Clock clock = new TestClock();

    @Mock
    IRecordLoginUseCase recordLogin;

    @Mock
    UnusualLogins unusualLogins;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    OpenSessionUseCase useCase;

    @Captor
    ArgumentCaptor<SessionEntity> session;

    @Test
    @DisplayName("records where the user came from and how they logged in, ends the sessions above the limit, tells the others")
    void opensSession() {
        SessionEntity stored = SessionEntity.builder().id(UUID.randomUUID()).build();
        when(recordLogin.execute(USER.getId(), OffsetDateTime.now(clock))).thenReturn(true);
        when(devices.execute(any(), eq(CLIENT))).thenReturn(DEVICE);
        when(sessions.insert(any())).thenReturn(stored);
        when(sessions.revokeLeastUsed(USER.getId(), 10, OffsetDateTime.now(clock))).thenReturn(List.of(OLDEST));

        assertThat(useCase.execute(USER, CLIENT, METHODS).getData()).isEqualTo(new OpenedSession(stored, USER, "device-token"));

        InOrder order = inOrder(recordLogin, devices, sessions, events);
        order.verify(recordLogin).execute(USER.getId(), OffsetDateTime.now(clock));
        order.verify(devices).execute(USER.getId(), CLIENT);
        order.verify(sessions).insert(session.capture());
        order.verify(events).fire(new SessionStarted(USER.getId(), stored.getId()));
        order.verify(sessions).revokeLeastUsed(USER.getId(), 10, OffsetDateTime.now(clock));
        order.verify(events).fire(new SessionEnded(USER.getId(), OLDEST));
        assertThat(session.getValue())
                .returns(USER.getId(), SessionEntity::getUserId)
                .returns("10.0.0.7", SessionEntity::getIpAddress)
                .returns("JUnit", SessionEntity::getUserAgent)
                .returns(DEVICE.id(), SessionEntity::getDeviceId)
                .returns(new Authentication(OffsetDateTime.now(clock), METHODS), SessionEntity::getAuthentication)
                .returns(OffsetDateTime.now(clock), SessionEntity::getLastUsedAt)
                .returns(OffsetDateTime.now(clock).plusDays(30), SessionEntity::getExpiresAt);
    }

    @Test
    @DisplayName("compares the login with the ones before, and tells when it is not as always")
    void unusual() {
        SessionEntity stored = SessionEntity.builder().id(UUID.randomUUID()).build();
        Set<LoginOddity> oddities = Set.of(LoginOddity.NEW_PLACE);
        when(recordLogin.execute(any(), any())).thenReturn(true);
        when(unusualLogins.look(USER.getId(), CLIENT, DEVICE)).thenReturn(oddities);
        when(devices.execute(any(), eq(CLIENT))).thenReturn(DEVICE);
        when(sessions.insert(any())).thenReturn(stored);

        useCase.execute(USER, CLIENT, METHODS);

        InOrder order = inOrder(unusualLogins, sessions, events);
        order.verify(unusualLogins).look(USER.getId(), CLIENT, DEVICE);
        order.verify(sessions).insert(any());
        order.verify(events).fire(new SessionStarted(USER.getId(), stored.getId()));
        order.verify(events).fire(new UnusualLogin(USER.getId(), stored.getId(), oddities, CLIENT));
    }

    @Test
    @DisplayName("opens nothing, and takes in no device, for an account that is not active")
    void inactiveUser() {
        when(recordLogin.execute(USER.getId(), OffsetDateTime.now(clock))).thenReturn(false);

        assertThat(useCase.execute(USER, CLIENT, METHODS))
                .returns(403, Result::getStatus)
                .returns("account_not_active", Result::getCode)
                .returns("This account is not active", Result::getError);
        verifyNoInteractions(devices, sessions, events);
    }

    @Test
    @DisplayName("can be asked to open nothing until the user confirms the e-mail")
    void unverifiedEmail() {
        when(recordLogin.execute(USER.getId(), OffsetDateTime.now(clock))).thenReturn(true);
        when(loginProperties.requireVerifiedEmail()).thenReturn(true);

        assertThat(useCase.execute(USER, CLIENT, METHODS))
                .returns(403, Result::getStatus)
                .returns("email_not_verified", Result::getCode)
                .returns("Confirm your e-mail to log in", Result::getError);
        verifyNoInteractions(devices, sessions, events);
    }

    @Test
    @DisplayName("lets in who confirmed the e-mail")
    void verifiedEmail() {
        UserEntity user = UserEntity.builder().id(UUID.randomUUID()).isEmailVerified(true).build();
        SessionEntity stored = SessionEntity.builder().id(UUID.randomUUID()).build();
        lenient().when(loginProperties.requireVerifiedEmail()).thenReturn(true);
        when(recordLogin.execute(any(), any())).thenReturn(true);
        when(devices.execute(any(), eq(CLIENT))).thenReturn(DEVICE);
        when(sessions.insert(any())).thenReturn(stored);

        assertThat(useCase.execute(user, CLIENT, METHODS).getData()).isEqualTo(new OpenedSession(stored, user, "device-token"));
    }
}
