package org.janus.modules.identity.port.out;

import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserCredentialsRepository extends GenericRepository<UserCredentialsEntity, UUID> {
    Optional<UserCredentialsEntity> findByUserId(UUID userId);
    boolean existsByUserId(UUID userId);
    boolean deleteByUserId(UUID userId);
}
