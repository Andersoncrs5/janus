package org.janus.modules.authentication.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * The user logged in.
 */
public record SessionStarted(UUID userId, UUID sessionId) implements UserEvent {

    @Override
    public String type() {
        return "session.started";
    }
}
