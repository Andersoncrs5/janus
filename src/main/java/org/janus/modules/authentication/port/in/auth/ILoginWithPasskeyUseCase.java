package org.janus.modules.authentication.port.in.auth;

import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.passkey.application.dto.passkey.RequestOptionsDTO;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

public interface ILoginWithPasskeyUseCase {

    /**
     * @return what the browser needs to know to ask for a passkey, whoever is there
     */
    RequestOptionsDTO options();

    Result<TokenResponse> execute(AuthenticationCredentialDTO credential, ClientInfo client);
}
