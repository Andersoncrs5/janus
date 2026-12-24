package org.janus.modules.authentication.application.dto.session;

import org.janus.modules.keys.domain.token.SignedToken;

import java.time.OffsetDateTime;

public record AccessTokenDTO(String token, OffsetDateTime expToken) {

    public static AccessTokenDTO of(SignedToken token) {
        return new AccessTokenDTO(token.value(), token.expiresAt());
    }
}
