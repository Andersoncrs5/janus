package org.janus.modules.passkey.port.in.passkey;

import org.janus.modules.passkey.application.dto.passkey.UserPasskeysDTO;

import java.util.UUID;

/**
 * What users do with their own passkeys.
 */
public interface IManagePasskeysUseCase {

    UserPasskeysDTO find(UUID userId);
}
