package org.janus.modules.oauth.port.in.client;

import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.client.ClientAuthentication;
import org.janus.shared.domain.result.Result;

/**
 * Finds out which application makes a request.
 */
public interface IAuthenticateClientUseCase {

    /**
     * @return the application, or the failure {@code invalid_client} of OAuth 2.0
     */
    Result<AuthenticatedClient> execute(ClientAuthentication authentication);
}
