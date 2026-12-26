package org.janus.modules.oauth.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.modules.oauth.application.dto.token.IdTokenHint;

import java.util.Optional;
import java.util.UUID;

/**
 * Reads the ID tokens that applications send back to say which login they mean. They may be over: an application does
 * it days after the login.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class IdTokenHints {

    private final ISignTokensUseCase tokenSigner;

    /**
     * @return nothing when Janus did not write the token
     */
    public Optional<IdTokenHint> read(String token) {
        return tokenSigner.recognize(TokenType.ID, token).map(claims -> new IdTokenHint(
                TokenClaims.audiencesOf(claims).iterator().next(),
                UUID.fromString((String) claims.get(TokenClaims.SUBJECT)),
                Optional.ofNullable((String) claims.get(TokenClaims.SESSION_ID)).map(UUID::fromString).orElse(null)));
    }
}
