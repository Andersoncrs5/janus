package org.janus.modules.apikey.port.in.key;

import org.janus.modules.apikey.application.dto.key.ApiKeyFilterDTO;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

/**
 * What an operator does with the keys of other users.
 */
public interface IAdministerApiKeysUseCase {

    Page<ApiKeyEntity> find(ApiKeyFilterDTO filter);

    Result<Void> revoke(UUID id, Caller operator);
}
