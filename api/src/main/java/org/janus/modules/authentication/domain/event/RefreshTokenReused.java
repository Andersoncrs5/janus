package org.janus.modules.authentication.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * Two parties had the same refresh token: one of them may have stolen it.
 */
public record RefreshTokenReused(UUID userId, UUID sessionId) implements UserEvent {

    @Override
    public String type() {
        return "session.refresh-token-reused";
    }
}
