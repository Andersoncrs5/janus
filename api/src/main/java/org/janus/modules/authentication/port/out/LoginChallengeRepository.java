package org.janus.modules.authentication.port.out;

import org.janus.modules.authentication.domain.session.WaitingLogin;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * The logins that wait for the second factor.
 */
public interface LoginChallengeRepository {

    void insert(WaitingLogin login, String tokenHash, OffsetDateTime expiresAt);

    /**
     * @return nothing when it expired
     */
    Optional<WaitingLogin> find(String tokenHash, OffsetDateTime now);

    /**
     * @return whether the login was still there
     */
    boolean delete(String tokenHash);

    void deleteByUserId(UUID userId);
}
