package org.janus.modules.apikey.port.in.key;

import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.shared.domain.result.Result;

import java.util.List;
import java.util.UUID;

/**
 * What users do with their own keys.
 */
public interface IManageApiKeysUseCase {

    /**
     * @return the keys that nobody revoked, the newest first
     */
    List<ApiKeyEntity> find(UUID userId);

    Result<Void> revoke(UUID userId, UUID id);

    void revokeAll(UUID userId);
}
