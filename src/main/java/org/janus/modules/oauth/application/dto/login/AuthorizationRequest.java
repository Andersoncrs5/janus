package org.janus.modules.oauth.application.dto.login;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.util.Set;

/**
 * What an application asks for when it sends a user to log in, as the browser brought it (OpenID Connect Core 1.0,
 * section 3.1.2.1). Nothing here can be trusted yet.
 *
 * @param repeated   a parameter that is there more than once
 * @param request    a token with all the parameters
 * @param requestUri where such a token is
 */
@Builder
public record AuthorizationRequest(
        @Nullable String clientId,
        @Nullable String redirectUri,
        @Nullable String responseType,
        Set<String> scopes,
        @Nullable String state,
        @Nullable String nonce,
        @Nullable String codeChallenge,
        @Nullable String codeChallengeMethod,
        @Nullable String resource,
        @Nullable String repeated,
        @Nullable String request,
        @Nullable String requestUri
) {
}
