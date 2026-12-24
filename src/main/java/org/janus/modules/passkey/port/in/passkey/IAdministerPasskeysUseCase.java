package org.janus.modules.passkey.port.in.passkey;

import org.janus.modules.passkey.application.dto.passkey.UserPasskeysDTO;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

/**
 * What operators do with the passkeys of the users.
 */
public interface IAdministerPasskeysUseCase {

    Result<UserPasskeysDTO> find(UUID userId);

    Result<Void> remove(UUID userId, UUID id, Caller operator);
}
