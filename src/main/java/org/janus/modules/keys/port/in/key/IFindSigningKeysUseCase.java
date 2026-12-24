package org.janus.modules.keys.port.in.key;

import org.janus.modules.keys.application.dto.key.SigningKeyDTO;

import java.util.List;

public interface IFindSigningKeysUseCase {

    /**
     * @return every key that the application ever had, the newest first
     */
    List<SigningKeyDTO> execute();
}
