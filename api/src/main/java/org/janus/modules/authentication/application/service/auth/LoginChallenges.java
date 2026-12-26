package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.domain.session.WaitingLogin;
import org.janus.modules.authentication.port.out.LoginChallengeRepository;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.LoginProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Remembers who gave the first factor and still has to give the second one.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LoginChallenges {

    private final LoginChallengeRepository repository;
    private final LoginProperties properties;
    private final Clock clock;

    public LoginOutcome.SecondFactorRequired create(WaitingLogin login) {
        String token = SecretTokens.generate();
        OffsetDateTime expiresAt = OffsetDateTime.now(clock).plus(properties.secondFactorTimeout());
        repository.insert(login, SecretTokens.hash(token), expiresAt);
        return new LoginOutcome.SecondFactorRequired(token, expiresAt);
    }

    public Optional<WaitingLogin> find(String token) {
        return repository.find(SecretTokens.hash(token), OffsetDateTime.now(clock));
    }

    /**
     * @return whether nobody finished this login before
     */
    public boolean finish(String token) {
        return repository.delete(SecretTokens.hash(token));
    }
}
