package org.janus.modules.apikey.port.in.key;

import org.janus.modules.apikey.application.dto.key.CreateApiKeyDTO;
import org.janus.modules.apikey.application.dto.key.NewApiKeyDTO;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

public interface ICreateApiKeyUseCase {

    /**
     * @param creator who gets the key, and may only give it what they may do themselves
     */
    Result<NewApiKeyDTO> execute(CreateApiKeyDTO dto, Caller creator);
}
