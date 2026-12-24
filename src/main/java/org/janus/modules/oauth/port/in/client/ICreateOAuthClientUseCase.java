package org.janus.modules.oauth.port.in.client;

import org.janus.modules.oauth.application.dto.client.NewOAuthClientDTO;
import org.janus.modules.oauth.application.dto.client.OAuthClientSettingsDTO;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

public interface ICreateOAuthClientUseCase {
    /**
     * @return the application with its secret, which nobody sees again
     */
    Result<NewOAuthClientDTO> execute(OAuthClientSettingsDTO settings, Caller operator);
}
