package org.janus.modules.oauth.port.in.token;

import org.janus.modules.oauth.application.dto.client.ClientAuthentication;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.application.dto.token.TokenRequest;
import org.janus.shared.domain.result.Result;

public interface IGiveTokensUseCase {
    /**
     * @return the tokens, or a failure with one of the codes of OAuth 2.0
     */
    Result<OAuthTokens> execute(TokenRequest request, ClientAuthentication authentication);
}
