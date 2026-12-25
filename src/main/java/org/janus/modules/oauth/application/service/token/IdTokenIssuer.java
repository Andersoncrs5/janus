package org.janus.modules.oauth.application.service.token;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.shared.domain.security.Hashes;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * Writes the ID token, which tells an application who logged in (OpenID Connect Core 1.0, section 2). It is of no use
 * in an API.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class IdTokenIssuer {

    private final ISignTokensUseCase tokenSigner;
    private final TokenProperties properties;

    /**
     * @param aboutUser   what the application may know about the user
     * @param accessToken the one that goes with this
     * @param nonce       what the application sent with the browser, so that it knows this login from any other
     */
    public String issue(
            OAuthClientEntity client,
            UserGrant grant,
            Map<String, Object> aboutUser,
            String accessToken,
            @Nullable String nonce
    ) {
        Map<String, Object> claims = new HashMap<>(aboutUser);
        claims.putAll(grant.toClaims());
        claims.put(TokenClaims.AUDIENCE, client.getClientId());
        claims.put("at_hash", hashOf(accessToken));
        if (nonce != null) {
            claims.put("nonce", nonce);
        }
        return tokenSigner.sign(TokenType.ID, claims, properties.accessLifetime()).value();
    }

    /**
     * @return the first half of the SHA-256, as the standard says for the tokens that are signed with RS256
     */
    private static String hashOf(String accessToken) {
        byte[] hash = Hashes.sha256(accessToken);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(hash, hash.length / 2));
    }
}
