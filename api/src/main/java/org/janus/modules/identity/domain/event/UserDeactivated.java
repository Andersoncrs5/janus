package org.janus.modules.identity.domain.event;

import java.util.UUID;

/**
 * The user may not use the system until somebody activates the account again.
 */
public record UserDeactivated(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.deactivated";
    }
}
