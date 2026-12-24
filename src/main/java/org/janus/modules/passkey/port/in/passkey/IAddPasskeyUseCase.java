package org.janus.modules.passkey.port.in.passkey;

import org.janus.modules.passkey.application.dto.passkey.AddPasskeyDTO;
import org.janus.modules.passkey.application.dto.passkey.CreationOptionsDTO;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IAddPasskeyUseCase {

    /**
     * @return what the browser needs to know to make a passkey
     */
    Result<CreationOptionsDTO> options(UUID userId);

    /**
     * Stores the passkey that the browser made.
     */
    Result<PasskeyEntity> add(UUID userId, AddPasskeyDTO dto);
}
