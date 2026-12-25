package org.janus.modules.passkey.port.in.passkey;

import org.janus.modules.passkey.application.dto.passkey.UserPasskeysDTO;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

/**
 * What users do with their own passkeys.
 */
public interface IManagePasskeysUseCase {

    UserPasskeysDTO find(UUID userId);

    Result<PasskeyEntity> rename(UUID userId, UUID id, String name);

    Result<Void> remove(UUID userId, UUID id);

    void removeAll(UUID userId);
}
