package org.janus.modules.alert.adapter.in.event;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.alert.domain.notice.SecurityNotice;
import org.janus.modules.alert.port.in.IRemindOfExpiringKeyUseCase;
import org.janus.modules.alert.port.in.ISendNoticeUseCase;
import org.janus.modules.alert.port.in.ITellOfDeadLettersUseCase;
import org.janus.modules.alert.port.in.ITellOfImpersonationUseCase;
import org.janus.modules.alert.port.in.ITellOfUnusualLoginUseCase;
import org.janus.modules.apikey.domain.event.ApiKeyCreated;
import org.janus.modules.apikey.domain.event.ApiKeyExpiring;
import org.janus.modules.authentication.domain.event.RefreshTokenReused;
import org.janus.modules.authentication.domain.event.UnusualLogin;
import org.janus.modules.authentication.domain.event.UserImpersonated;
import org.janus.modules.device.domain.event.DeviceTrusted;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.domain.event.UserDataCopied;
import org.janus.modules.identity.domain.event.UserEvent;
import org.janus.modules.mfa.domain.event.RecoveryCodeUsed;
import org.janus.modules.mfa.domain.event.RecoveryCodesRenewed;
import org.janus.modules.mfa.domain.event.SecondFactorDisabled;
import org.janus.modules.mfa.domain.event.SecondFactorEnabled;
import org.janus.modules.passkey.domain.event.PasskeyAdded;
import org.janus.modules.passkey.domain.event.PasskeyRemoved;
import org.janus.modules.reliability.domain.event.DeadLettersFound;
import org.janus.modules.social.domain.event.SocialLoginAdded;
import org.janus.modules.social.domain.event.SocialLoginRemoved;

/**
 * Runs in the transaction of who caused the event, so nobody hears about something that did not happen.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SecurityEvents {

    private final ISendNoticeUseCase sendNotice;
    private final IRemindOfExpiringKeyUseCase remindOfExpiringKey;
    private final ITellOfUnusualLoginUseCase tellOfUnusualLogin;
    private final ITellOfImpersonationUseCase tellOfImpersonation;
    private final ITellOfDeadLettersUseCase tellOfDeadLetters;

    void tell(@Observes UserEvent event) {
        SecurityNotice notice = noticeOf(event);
        if (notice != null) {
            sendNotice.execute(event.userId(), notice);
        }
    }

    void remind(@Observes ApiKeyExpiring event) {
        remindOfExpiringKey.execute(event);
    }

    void ask(@Observes UnusualLogin event) {
        tellOfUnusualLogin.execute(event);
    }

    void explain(@Observes UserImpersonated event) {
        tellOfImpersonation.execute(event);
    }

    void warn(@Observes DeadLettersFound event) {
        tellOfDeadLetters.execute(event);
    }

    @Nullable
    private static SecurityNotice noticeOf(UserEvent event) {
        return switch (event) {
            case PasswordChanged _ -> SecurityNotice.PASSWORD_CHANGED;
            case SecondFactorEnabled _ -> SecurityNotice.SECOND_FACTOR_ENABLED;
            case SecondFactorDisabled _ -> SecurityNotice.SECOND_FACTOR_DISABLED;
            case RecoveryCodesRenewed _ -> SecurityNotice.RECOVERY_CODES_RENEWED;
            case RecoveryCodeUsed _ -> SecurityNotice.RECOVERY_CODE_USED;
            case PasskeyAdded _ -> SecurityNotice.PASSKEY_ADDED;
            case PasskeyRemoved _ -> SecurityNotice.PASSKEY_REMOVED;
            case SocialLoginAdded _ -> SecurityNotice.SOCIAL_LOGIN_ADDED;
            case SocialLoginRemoved _ -> SecurityNotice.SOCIAL_LOGIN_REMOVED;
            case DeviceTrusted _ -> SecurityNotice.DEVICE_TRUSTED;
            case ApiKeyCreated _ -> SecurityNotice.API_KEY_CREATED;
            case UserDataCopied _ -> SecurityNotice.DATA_COPIED;
            case RefreshTokenReused _ -> SecurityNotice.SESSION_COPIED;
            default -> null;
        };
    }
}
