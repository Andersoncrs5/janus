package org.janus.modules.social.port.out;

import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SocialLoginRepository extends GenericRepository<SocialLoginEntity, UUID> {

    /**
     * @return the oldest first
     */
    List<SocialLoginEntity> findByUserId(UUID userId);

    /**
     * @param subject how the provider calls the user
     */
    Optional<SocialLoginEntity> findByIdentityForUpdate(String provider, String subject);

    void deleteByUserId(UUID userId);
}
