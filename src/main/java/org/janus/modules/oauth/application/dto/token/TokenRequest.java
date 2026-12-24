package org.janus.modules.oauth.application.dto.token;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.util.Set;

/**
 * What an application asks for.
 *
 * @param scopes   everything that it may have, when there are none
 * @param resource who the token is for (RFC 8707)
 */
@Builder
public record TokenRequest(@Nullable String grantType, Set<String> scopes, @Nullable String resource) {

    public TokenRequest {
        scopes = scopes == null ? Set.of() : scopes;
    }
}
