package org.janus.modules.identity.domain.event;

import java.util.UUID;

/**
 * The user has another name or username.
 */
public record UserUpdated(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.updated";
    }
}
