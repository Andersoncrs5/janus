package org.janus.modules.identity.domain.event;

import java.util.UUID;

/**
 * Somebody got a copy of everything that Janus knows about the user.
 */
public record UserDataCopied(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.data-copied";
    }
}
