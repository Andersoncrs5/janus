package org.janus.modules.sso.domain.session;

import java.util.UUID;

/**
 * The session that a browser goes on with.
 *
 * @param staysLoggedIn whether it goes on after the browser closes, or after a long time without use
 */
public record BrowserSession(UUID userId, UUID sessionId, boolean staysLoggedIn) {
}
