package org.janus.modules.sso.domain.session;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The session that a browser goes on with.
 *
 * @param staysLoggedIn whether it goes on after the browser closes, or after a long time without use
 * @param lastUsedAt    when the browser was last here. Applications use the session too, but they are not the user
 */
public record BrowserSession(UUID userId, UUID sessionId, boolean staysLoggedIn, OffsetDateTime lastUsedAt) {
}
