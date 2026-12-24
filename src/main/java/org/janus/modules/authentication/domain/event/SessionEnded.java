package org.janus.modules.authentication.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * Somebody or something ended a session before its time. Nothing tells about the ones that only expire.
 */
public record SessionEnded(UUID userId, UUID sessionId) implements UserEvent {

    @Override
    public String type() {
        return "session.ended";
    }
}
