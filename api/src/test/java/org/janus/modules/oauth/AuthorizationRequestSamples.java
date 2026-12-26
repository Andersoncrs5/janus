package org.janus.modules.oauth;

import org.janus.modules.oauth.application.dto.login.AuthorizationRequest;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;

import java.util.Set;

/**
 * What applications ask for, for the tests.
 */
public final class AuthorizationRequestSamples {

    public static final String CHALLENGE = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM";

    private AuthorizationRequestSamples() {
    }

    /**
     * A request with nothing wrong.
     */
    public static AuthorizationRequest.AuthorizationRequestBuilder of(OAuthClientEntity client) {
        return AuthorizationRequest.builder()
                .clientId(client.getClientId())
                .redirectUri(client.getRedirectUris().iterator().next())
                .responseType("code")
                .scopes(Set.of("openid"))
                .state("abc")
                .nonce("n-0S6")
                .codeChallenge(CHALLENGE)
                .codeChallengeMethod("S256")
                .prompts(Set.of())
                .acrValues(Set.of());
    }
}
