package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.port.out.LoginChallengeRepository;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.LoginProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Remembers who gave the right password and still has to give the second factor.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LoginChallenges {

    private final LoginChallengeRepository repository;
    private final LoginProperties properties;
    private final Clock clock;

    public LoginOutcome.SecondFactorRequired create(UUID userId) {
        String token = SecretTokens.generate();
        OffsetDateTime expiresAt = OffsetDateTime.now(clock).plus(properties.secondFactorTimeout());
        repository.insert(userId, SecretTokens.hash(token), expiresAt);
        return new LoginOutcome.SecondFactorRequired(token, expiresAt);
    }

    public Optional<UUID> userOf(String token) {
        return repository.findUserId(SecretTokens.hash(token), OffsetDateTime.now(clock));
    }

    /**
     * @return whether nobody finished this login before
     */
    public boolean finish(String token) {
        return repository.delete(SecretTokens.hash(token));
    }
}
