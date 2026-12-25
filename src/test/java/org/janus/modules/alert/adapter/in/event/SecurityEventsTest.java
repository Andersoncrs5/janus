package org.janus.modules.alert.adapter.in.event;

import io.quarkus.test.InjectMock;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import org.janus.modules.alert.domain.notice.SecurityNotice;
import org.janus.modules.alert.port.in.IRemindOfExpiringKeyUseCase;
import org.janus.modules.alert.port.in.ISendNoticeUseCase;
import org.janus.modules.alert.port.in.ITellOfImpersonationUseCase;
import org.janus.modules.alert.port.in.ITellOfUnusualLoginUseCase;
import org.janus.modules.apikey.domain.event.ApiKeyCreated;
import org.janus.modules.apikey.domain.event.ApiKeyExpiring;
import org.janus.modules.authentication.domain.event.RefreshTokenReused;
import org.janus.modules.authentication.domain.event.SessionStarted;
import org.janus.modules.authentication.domain.event.UnusualLogin;
import org.janus.modules.authentication.domain.event.UserImpersonated;
import org.janus.modules.authentication.domain.session.LoginOddity;
import org.janus.modules.authorization.domain.event.RoleChanged;
import org.janus.modules.device.domain.event.DeviceRegistered;
import org.janus.modules.device.domain.event.DeviceTrustEnded;
import org.janus.modules.device.domain.event.DeviceTrusted;
import org.janus.modules.device.domain.recognition.DevicePlatform;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.domain.event.UserDataCopied;
import org.janus.modules.identity.domain.event.UserUpdated;
import org.janus.modules.mfa.domain.event.RecoveryCodeUsed;
import org.janus.modules.mfa.domain.event.RecoveryCodesRenewed;
import org.janus.modules.mfa.domain.event.SecondFactorDisabled;
import org.janus.modules.mfa.domain.event.SecondFactorEnabled;
import org.janus.modules.passkey.domain.event.PasskeyAdded;
import org.janus.modules.passkey.domain.event.PasskeyRemoved;
import org.janus.modules.social.domain.event.SocialLoginAdded;
import org.janus.modules.social.domain.event.SocialLoginRemoved;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("SecurityEvents")
class SecurityEventsTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    @InjectMock
    ISendNoticeUseCase sendNotice;
    @InjectMock
    IRemindOfExpiringKeyUseCase remind;
    @InjectMock
    ITellOfUnusualLoginUseCase tellOfUnusualLogin;
    @InjectMock
    ITellOfImpersonationUseCase tellOfImpersonation;

    @Inject
    Event<DomainEvent> events;

    static Stream<Arguments> events() {
        return Stream.of(
                arguments(new PasswordChanged(USER), SecurityNotice.PASSWORD_CHANGED),
                arguments(new SecondFactorEnabled(USER), SecurityNotice.SECOND_FACTOR_ENABLED),
                arguments(new SecondFactorDisabled(USER), SecurityNotice.SECOND_FACTOR_DISABLED),
                arguments(new RecoveryCodesRenewed(USER), SecurityNotice.RECOVERY_CODES_RENEWED),
                arguments(new RecoveryCodeUsed(USER), SecurityNotice.RECOVERY_CODE_USED),
                arguments(new PasskeyAdded(USER, OTHER), SecurityNotice.PASSKEY_ADDED),
                arguments(new PasskeyRemoved(USER, OTHER), SecurityNotice.PASSKEY_REMOVED),
                arguments(new SocialLoginAdded(USER, OTHER, "google"), SecurityNotice.SOCIAL_LOGIN_ADDED),
                arguments(new SocialLoginRemoved(USER, OTHER, "google"), SecurityNotice.SOCIAL_LOGIN_REMOVED),
                arguments(new DeviceTrusted(USER, OTHER, OffsetDateTime.now()), SecurityNotice.DEVICE_TRUSTED),
                arguments(new ApiKeyCreated(USER, OTHER), SecurityNotice.API_KEY_CREATED),
                arguments(new UserDataCopied(USER), SecurityNotice.DATA_COPIED),
                arguments(new RefreshTokenReused(USER, OTHER), SecurityNotice.SESSION_COPIED));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("events")
    @DisplayName("tells the user about what somebody who got into the account would do")
    void tells(DomainEvent event, SecurityNotice notice) {
        events.fire(event);

        verify(sendNotice).execute(USER, notice);
        verifyNoMoreInteractions(sendNotice);
    }

    @Test
    @DisplayName("says nothing about what happens every day")
    void ignores() {
        events.fire(new SessionStarted(USER, OTHER));
        events.fire(new UserUpdated(USER, List.of("username")));
        events.fire(new RoleChanged(OTHER, Change.CREATED));
        events.fire(new DeviceRegistered(USER, OTHER, DevicePlatform.WEB));
        events.fire(new DeviceTrustEnded(USER, OTHER));

        verifyNoInteractions(sendNotice);
    }

    @Test
    @DisplayName("asks the user whether an unusual login was theirs")
    void asks() {
        UnusualLogin event = new UnusualLogin(
                USER, OTHER, Set.of(LoginOddity.NEW_PLACE), new ClientInfo("203.0.113.9", "Firefox"));

        events.fire(event);

        verify(tellOfUnusualLogin).execute(event);
        verifyNoInteractions(sendNotice);
    }

    @Test
    @DisplayName("reminds the user of a key that stops working soon")
    void reminds() {
        ApiKeyExpiring event = new ApiKeyExpiring(USER, OTHER, "janus_Ab12", OffsetDateTime.now().plusDays(7));

        events.fire(event);

        verify(remind).execute(event);
        verifyNoInteractions(sendNotice);
    }

    @Test
    @DisplayName("explains to the user why an operator is in the account")
    void impersonation() {
        UserImpersonated event = new UserImpersonated(USER, UUID.randomUUID(), "Ticket 4512");

        events.fire(event);

        verify(tellOfImpersonation).execute(event);
    }
}
