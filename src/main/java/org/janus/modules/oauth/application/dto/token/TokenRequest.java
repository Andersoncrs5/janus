package org.janus.modules.oauth.application.dto.token;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.util.Set;

/**
 * What an application asks for.
 *
 * @param scopes       everything that it may have, when there are none
 * @param resource     who the token is for (RFC 8707)
 * @param code         what the browser of the user brought from the login
 * @param redirectUri  where the browser took the code
 * @param codeVerifier what only the application that started the login knows (RFC 7636)
 * @param refreshToken what the application got with the last tokens
 */
@Builder
public record TokenRequest(
        @Nullable String grantType,
        Set<String> scopes,
        @Nullable String resource,
        @Nullable String code,
        @Nullable String redirectUri,
        @Nullable String codeVerifier,
        @Nullable String refreshToken
) {


    public TokenRequest {
        scopes = scopes == null ? Set.of() : scopes;
    }
}
