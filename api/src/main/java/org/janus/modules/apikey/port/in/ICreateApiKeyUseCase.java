package org.janus.modules.apikey.port.in;

import org.janus.modules.apikey.application.dto.CreateApiKeyDTO;
import org.janus.modules.apikey.application.dto.NewApiKeyDTO;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

public interface ICreateApiKeyUseCase {

    /**
     * @param creator who gets the key, and may only give it what they may do themselves
     */
    Result<NewApiKeyDTO> execute(CreateApiKeyDTO dto, Caller creator);
}
