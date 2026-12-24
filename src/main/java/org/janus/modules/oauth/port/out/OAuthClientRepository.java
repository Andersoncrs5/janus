package org.janus.modules.oauth.port.out;

import org.janus.modules.oauth.application.dto.client.OAuthClientFilterDTO;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.shared.domain.base.GenericRepository;
import org.janus.shared.domain.page.Page;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface OAuthClientRepository extends GenericRepository<OAuthClientEntity, UUID> {

    Page<OAuthClientEntity> findAll(OAuthClientFilterDTO filter);

    Optional<OAuthClientEntity> findByClientId(String clientId);

    List<OAuthClientEntity> findAllByIds(Set<UUID> ids);
}
