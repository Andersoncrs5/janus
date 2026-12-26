package org.janus.modules.keys.application.dto.key;

import org.janus.modules.keys.domain.key.SigningKeyStatus;

import java.time.OffsetDateTime;

/**
 * What there is to know about a key without its secret. The public half is in the JWKS.
 */
public record SigningKeyDTO(
        String kid,
        String algorithm,
        SigningKeyStatus status,
        OffsetDateTime activeFrom,
        OffsetDateTime expiresAt,
        OffsetDateTime revokedAt
) {
}
