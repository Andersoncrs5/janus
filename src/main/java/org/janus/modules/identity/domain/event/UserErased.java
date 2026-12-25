package org.janus.modules.identity.domain.event;

import java.util.UUID;

/**
 * Janus does not know who the user was anymore. The other systems have to forget them too.
 */
public record UserErased(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.erased";
    }
}
