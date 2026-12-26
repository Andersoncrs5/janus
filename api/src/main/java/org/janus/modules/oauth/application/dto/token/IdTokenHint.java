package org.janus.modules.oauth.application.dto.token;

import jakarta.annotation.Nullable;

import java.util.UUID;

/**
 * Which login an application means when it sends an ID token back.
 *
 * @param clientId  the application that got the token
 * @param sessionId of the user in Janus, {@code null} when Janus did not remember it anymore
 */
public record IdTokenHint(String clientId, UUID userId, @Nullable UUID sessionId) {
}
