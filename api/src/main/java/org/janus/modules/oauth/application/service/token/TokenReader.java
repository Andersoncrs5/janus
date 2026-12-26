package org.janus.modules.oauth.application.service.token;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.modules.oauth.application.dto.token.IssuedToken;
import org.janus.modules.oauth.port.out.OAuthRefreshTokenRepository;
import org.janus.shared.domain.security.SecretTokens;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Finds out what a text is that an application shows as a token.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class TokenReader {

    private final OAuthRefreshTokenRepository refreshTokens;
    private final ISignTokensUseCase tokenSigner;

    /**
     * @return empty when it is no token of an application, or an access token that expired
     */
    public Optional<IssuedToken> read(String token) {
        return refreshTokens.find(SecretTokens.hash(token))
                .<IssuedToken>map(IssuedToken.Refresh::new)
                .or(() -> tokenSigner.read(TokenType.ACCESS, token).map(TokenReader::accessToken));
    }

    /**
     * @return {@code null} for the token of a session, which belongs to no application
     */
    @Nullable
    private static IssuedToken accessToken(Map<String, Object> claims) {
        String grantId = (String) claims.get(UserTokenIssuer.GRANT_ID);
        if (grantId != null) {
            return new IssuedToken.OfUser(UUID.fromString(grantId), claims);
        }
        return claims.containsKey(TokenClaims.CLIENT_ID) ? new IssuedToken.OfApplication(claims) : null;
    }
}
