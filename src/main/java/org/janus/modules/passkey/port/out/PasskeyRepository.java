package org.janus.modules.passkey.port.out;

import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.util.List;
import java.util.UUID;

public interface PasskeyRepository extends GenericRepository<PasskeyEntity, UUID> {

    /**
     * @return the oldest first
     */
    List<PasskeyEntity> findByUserId(UUID userId);
}
