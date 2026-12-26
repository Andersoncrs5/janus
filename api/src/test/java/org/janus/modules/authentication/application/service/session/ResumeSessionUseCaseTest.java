package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.device.port.in.IRecognizeDeviceUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ResumeSessionUseCase")
class ResumeSessionUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "Firefox");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC);
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).isActive(true).build();
    private static final SessionEntity SESSION = SessionEntity.builder()
            .id(UUID.randomUUID()).userId(USER.getId()).deviceId(UUID.randomUUID()).build();

    @Mock
    SessionRepository sessions;
    @Mock
    IRecognizeDeviceUseCase devices;
    @Mock
    IFindUserByIdUseCase findUser;
    @Spy
    SessionProperties properties = ConfigMappings.of(SessionProperties.class, Map.of());
    @Spy
    Clock clock = new TestClock();
    @InjectMocks
    ResumeSessionUseCase useCase;

    @Test
    @DisplayName("renews the session, if somebody used it lately, and says whose it is")
    void resumes() {
        when(sessions.renew(SESSION.getId(), CLIENT, NOW, NOW.minusDays(7))).thenReturn(Optional.of(SESSION));
        when(findUser.execute(USER.getId())).thenReturn(Result.ok(USER));

        assertThat(useCase.execute(SESSION.getId(), CLIENT)).contains(new OpenedSession(SESSION, USER));

        InOrder order = inOrder(sessions, devices, findUser);
        order.verify(sessions).renew(SESSION.getId(), CLIENT, NOW, NOW.minusDays(7));
        order.verify(devices).see(SESSION.getDeviceId(), CLIENT);
        order.verify(findUser).execute(USER.getId());
    }

    @Test
    @DisplayName("gives nothing when the session is over")
    void endedSession() {
        when(sessions.renew(SESSION.getId(), CLIENT, NOW, NOW.minusDays(7))).thenReturn(Optional.empty());

        assertThat(useCase.execute(SESSION.getId(), CLIENT)).isEmpty();

        verifyNoInteractions(findUser);
    }

    static Stream<Result<UserEntity>> nobody() {
        return Stream.of(
                Result.notFound("User not found"),
                Result.ok(UserEntity.builder().id(USER.getId()).isActive(false).build()));
    }

    @ParameterizedTest
    @MethodSource("nobody")
    @DisplayName("gives nothing when the user was deleted or deactivated")
    void endedUser(Result<UserEntity> user) {
        when(sessions.renew(SESSION.getId(), CLIENT, NOW, NOW.minusDays(7))).thenReturn(Optional.of(SESSION));
        when(findUser.execute(USER.getId())).thenReturn(user);

        assertThat(useCase.execute(SESSION.getId(), CLIENT)).isEmpty();
    }

    @Test
    @DisplayName("looks at a session without using it")
    void finds() {
        when(sessions.findActiveById(SESSION.getId(), NOW, NOW.minusDays(7))).thenReturn(Optional.of(SESSION));
        when(findUser.execute(USER.getId())).thenReturn(Result.ok(USER));

        assertThat(useCase.find(SESSION.getId())).contains(new OpenedSession(SESSION, USER));

        verify(sessions, never()).renew(any(), any(), any(), any());
    }

    @Test
    @DisplayName("finds nothing when the session is over")
    void findsNothing() {
        when(sessions.findActiveById(SESSION.getId(), NOW, NOW.minusDays(7))).thenReturn(Optional.empty());

        assertThat(useCase.find(SESSION.getId())).isEmpty();
    }

    @Test
    @DisplayName("keeps a session that is used by something that is not the user")
    void keeps() {
        useCase.keepAlive(SESSION.getId());

        verify(sessions).use(SESSION.getId(), NOW);
        verifyNoMoreInteractions(sessions, findUser);
    }
}
