package org.janus.modules.keys.domain.token;

import java.time.OffsetDateTime;

/**
 * @param value     the token in its compact form
 * @param id        the {@code jti} claim
 * @param expiresAt the {@code exp} claim
 */
public record SignedToken(String value, String id, OffsetDateTime expiresAt) {
}
