package org.janus.modules.oauth.domain.login;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * What takes a login from the browser to the server of the application, which changes it for tokens. It lasts a minute
 * and works once.
 *
 * @param sessionId   of the user, who logged in to Janus
 * @param redirectUri where the browser took it
 * @param scopes      what the application may have
 * @param resource    who the tokens are for, when the application said it
 * @param nonce       what the application wants to see in the ID token
 */
@Builder
public record AuthorizationCode(
        UUID id,
        UUID clientId,
        UUID sessionId,
        String redirectUri,
        Set<String> scopes,
        @Nullable String resource,
        @Nullable String nonce,
        @Nullable CodeChallenge challenge,
        OffsetDateTime expiresAt
) {
}
