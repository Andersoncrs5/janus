package org.janus.modules.passkey.port.out;

import org.janus.modules.passkey.domain.ceremony.PasskeyUse;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PasskeyRepository extends GenericRepository<PasskeyEntity, UUID> {

    /**
     * @return the oldest first
     */
    List<PasskeyEntity> findByUserId(UUID userId);

    Optional<PasskeyEntity> findByCredentialId(String credentialId);

    void deleteByUserId(UUID userId);

    /**
     * @return whether the passkey still exists
     */
    boolean recordUse(UUID id, PasskeyUse use, OffsetDateTime at);
}
