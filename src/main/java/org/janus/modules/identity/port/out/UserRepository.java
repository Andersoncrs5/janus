package org.janus.modules.identity.port.out;

import org.janus.modules.identity.application.dto.user.UserFilterDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.base.GenericRepository;
import org.janus.shared.domain.page.Page;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends GenericRepository<UserEntity, UUID> {
    Page<UserEntity> findAll(UserFilterDTO dto);

    Optional<UserEntity> findByEmail(String email);

    /**
     * @return whether the user is active, so the login is recorded
     */
    boolean recordLogin(UUID id, OffsetDateTime at);
}
