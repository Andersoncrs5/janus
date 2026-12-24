package org.janus.modules.sso.application.dto.session;

import jakarta.annotation.Nullable;

import java.time.OffsetDateTime;

/**
 * What a browser shows to go on with a session.
 *
 * @param expiresAt when the browser may forget it, {@code null} when it does as soon as it closes
 */
public record BrowserToken(String value, @Nullable OffsetDateTime expiresAt) {
}
