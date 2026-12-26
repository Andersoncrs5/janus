package org.janus.modules.oauth.domain.login;

import jakarta.annotation.Nullable;
import lombok.Builder;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.oauth.domain.scope.OidcScope;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What an application got from a user who logged in to it. All the tokens of this login come from it, and end with it.
 *
 * @param id             the one of the code that took the login to the application
 * @param sessionId      of the user in Janus, while Janus remembers it
 * @param scopes         what the application may have
 * @param resource       who the tokens are for, when the application said it at the login
 * @param authentication how the user proved who they are
 * @param expiresAt      when the application has to ask for another login
 */
@Builder(toBuilder = true)
public record UserGrant(
        UUID id,
        UUID clientId,
        UUID userId,
        @Nullable UUID sessionId,
        Set<String> scopes,
        @Nullable String resource,
        Authentication authentication,
        OffsetDateTime lastUsedAt,
        OffsetDateTime expiresAt
) {

    /**
     * @return what the tokens of this say about the login
     */
    public Map<String, Object> toClaims() {
        Map<String, Object> claims = new HashMap<>(authentication.toClaims());
        if (sessionId != null) {
            claims.put(TokenClaims.SESSION_ID, sessionId.toString());
        }
        return claims;
    }

    /**
     * @return whether the application goes on after the user logs out
     */
    public boolean isOffline() {
        return scopes.contains(OidcScope.OFFLINE_ACCESS.getValue());
    }
}
