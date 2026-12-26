package org.janus.modules.identity.port.out;

import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserCredentialsRepository extends GenericRepository<UserCredentialsEntity, UUID> {

    Optional<UserCredentialsEntity> findByUserId(UUID userId);

    /**
     * Stores another hash of the same password. Does nothing if the password changed in the meantime.
     */
    void replaceHash(UUID userId, String hash, String newHash);
}
