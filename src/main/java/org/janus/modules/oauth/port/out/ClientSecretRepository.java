package org.janus.modules.oauth.port.out;

import org.janus.modules.oauth.domain.entity.ClientSecretEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.util.UUID;

public interface ClientSecretRepository extends GenericRepository<ClientSecretEntity, UUID> {
}
