package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.authentication.domain.event.LoginRefused;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.event.Refusal;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

import static java.util.Objects.requireNonNullElse;

/**
 * Records each step of each login, and tells about the ones that did not work.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LoginJournal {

    private final LoginAttemptRepository attempts;
    private final Event<Refusal> refusals;

    /**
     * @param login what the user got
     */
    public void record(UserEntity user, ClientInfo client, Result<?> login) {
        if (login.isSuccess()) {
            insert(user.getEmail(), user.getId(), client, null);
        } else {
            failed(user.getEmail(), user.getId(), client, requireNonNullElse(login.getCode(), "other"));
        }
    }

    /**
     * The password was right, and the login goes on with the second factor.
     */
    public void needsSecondFactor(UserEntity user, ClientInfo client) {
        insert(user.getEmail(), user.getId(), client, "mfa_required");
    }

    /**
     * @param userId {@code null} when nobody has the e-mail
     * @param reason code of the answer
     */
    public void failed(String email, UUID userId, ClientInfo client, String reason) {
        insert(email, userId, client, reason);
        refusals.fire(new LoginRefused(userId, reason));
    }

    /**
     * For when nobody knows which account somebody tried to enter: a passkey and an account at another system say it
     * only when they are right.
     */
    public void refused(String reason) {
        refusals.fire(new LoginRefused(null, reason));
    }

    private void insert(String email, UUID userId, ClientInfo client, String failure) {
        attempts.insert(LoginAttemptEntity.builder()
                .userId(userId)
                .emailAttempted(email)
                .ipAddress(client.ipAddress())
                .userAgent(client.userAgent())
                .success(failure == null)
                .failureReason(failure)
                .build());
    }
}
