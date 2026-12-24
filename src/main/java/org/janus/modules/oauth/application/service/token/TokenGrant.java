package org.janus.modules.oauth.application.service.token;

import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.application.dto.token.TokenRequest;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.shared.domain.result.Result;

/**
 * One way to get tokens.
 */
public interface TokenGrant {

    GrantType type();

    /**
     * @param client an application that may use this way
     */
    Result<OAuthTokens> give(AuthenticatedClient client, TokenRequest request);
}
