package org.janus.modules.oauth.application.dto.token;

import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.shared.domain.security.Caller;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * An application that acts for itself with a token, while it may.
 *
 * @param secretId the secret that it got the token with
 * @param scopes   what is left of what the token is for
 */
public record ActiveApplication(OAuthClientEntity client, UUID secretId, Set<String> scopes) {

    /**
     * @param claims of the token
     */
    public Caller toCaller(Map<String, Object> claims) {
        return Caller.builder()
                .type(Caller.Type.APPLICATION)
                .credentialId(secretId)
                .applicationId(client.getId())
                .permissions(scopes)
                .expiresAt(TokenClaims.expirationOf(claims))
                .build();
    }
}
