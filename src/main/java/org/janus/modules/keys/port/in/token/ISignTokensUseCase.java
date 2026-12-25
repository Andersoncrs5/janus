package org.janus.modules.keys.port.in.token;

import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.modules.keys.domain.token.TokenType;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * Signs and verifies tokens with the keys of the application.
 */
public interface ISignTokensUseCase {

    /**
     * Adds the issuer, the dates and an identifier to the claims, and signs them.
     */
    SignedToken sign(TokenType type, Map<String, Object> claims, Duration lifetime);

    /**
     * @return the claims, or empty when the token is not of this kind, was not issued here, is for somebody else, was
     * changed or expired
     */
    Optional<Map<String, Object>> verify(TokenType type, String audience, String token);

    /**
     * Reads a token, whoever it is for. Only for who looks after the tokens: a token for another one proves nothing.
     *
     * @return the claims, or empty when the token is not of this kind, was not issued here, was changed or expired
     */
    Optional<Map<String, Object>> read(TokenType type, String token);

    /**
     * Reads a token that was issued here at any time. It says who or what the token was about, and nothing about now,
     * so it must not let anybody in.
     *
     * @return the claims, or empty when the token is not of this kind, was not issued here or was changed
     */
    Optional<Map<String, Object>> recognize(TokenType type, String token);
}
