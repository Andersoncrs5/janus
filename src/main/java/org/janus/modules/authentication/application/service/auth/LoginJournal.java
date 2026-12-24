package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

import static java.util.Objects.requireNonNullElse;

/**
 * Records each step of each login.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LoginJournal {

    private final LoginAttemptRepository attempts;

    /**
     * @param login what the user got
     */
    public void record(UserEntity user, ClientInfo client, Result<?> login) {
        String reason = login.isSuccess() ? null : requireNonNullElse(login.getCode(), "other");
        insert(user.getEmail(), user.getId(), client, reason);
    }

    /**
     * @param userId {@code null} when nobody has the e-mail
     * @param reason code of the answer
     */
    public void failed(String email, UUID userId, ClientInfo client, String reason) {
        insert(email, userId, client, reason);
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
