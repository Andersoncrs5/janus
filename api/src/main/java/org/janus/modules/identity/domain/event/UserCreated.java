package org.janus.modules.identity.domain.event;

import java.util.UUID;

/**
 * There is a new user, who may already log in.
 */
public record UserCreated(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.created";
    }
}
