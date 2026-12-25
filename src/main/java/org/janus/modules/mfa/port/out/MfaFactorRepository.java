package org.janus.modules.mfa.port.out;

import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.util.Optional;
import java.util.UUID;

public interface MfaFactorRepository extends GenericRepository<MfaFactorEntity, UUID> {

    Optional<MfaFactorEntity> findByUserId(UUID userId);

    Optional<MfaFactorEntity> findByUserIdForUpdate(UUID userId);

    /**
     * Records the step of a code, unless that code or a later one was already used.
     */
    boolean useStep(UUID id, long step);

    /**
     * Deletes the factor for good, because nobody needs the secret anymore.
     */
    int deleteByUserId(UUID userId);
}
