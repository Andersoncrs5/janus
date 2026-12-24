package org.janus.modules.authentication.port.in.auth;

import org.janus.modules.authentication.application.dto.auth.CompleteLoginDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

public interface ICompleteLoginUseCase {

    /**
     * Opens the session of a login that waited for the second factor.
     */
    Result<TokenResponse> execute(CompleteLoginDTO dto, ClientInfo client);
}
