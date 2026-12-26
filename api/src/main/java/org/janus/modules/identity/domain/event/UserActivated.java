package org.janus.modules.identity.domain.event;

import java.util.UUID;

/**
 * The user may use the system again.
 */
public record UserActivated(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.activated";
    }
}
