package org.janus.modules.passkey.application.service.passkey;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.passkey.domain.ceremony.Ceremony;
import org.janus.modules.passkey.port.out.PasskeyChallengeRepository;
import org.janus.modules.passkey.port.out.PasskeyVerifier;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.PasskeyProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * What the authenticators have to sign, so that nobody can use an answer that they saw before.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class PasskeyChallenges {

    private final PasskeyChallengeRepository repository;
    private final PasskeyVerifier verifier;
    private final PasskeyProperties properties;
    private final Clock clock;

    /**
     * @param userId who has to answer, or null when anybody can
     */
    public String create(Ceremony ceremony, @Nullable UUID userId) {
        String challenge = SecretTokens.generate();
        OffsetDateTime end = OffsetDateTime.now(clock).plus(properties.timeout());
        repository.insert(ceremony, userId, SecretTokens.hash(challenge), end);
        return challenge;
    }

    /**
     * Takes the challenge that the browser answers. It works once, even if the answer turns out to be wrong.
     */
    public Optional<String> take(Ceremony ceremony, @Nullable UUID userId, String clientData) {
        return verifier.challengeOf(clientData).filter(challenge -> repository.delete(
                ceremony, userId, SecretTokens.hash(challenge), OffsetDateTime.now(clock)));
    }
}
