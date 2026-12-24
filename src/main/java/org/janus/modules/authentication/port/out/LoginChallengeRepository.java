package org.janus.modules.authentication.port.out;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * The logins that wait for the second factor.
 */
public interface LoginChallengeRepository {

    void insert(UUID userId, String tokenHash, OffsetDateTime expiresAt);

    /**
     * @return whose login it is, if it did not expire
     */
    Optional<UUID> findUserId(String tokenHash, OffsetDateTime now);

    /**
     * @return whether the login was still there
     */
    boolean delete(String tokenHash);

    void deleteByUserId(UUID userId);
}
