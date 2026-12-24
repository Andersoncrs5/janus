package org.janus.modules.apikey.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * A program can act for the user.
 */
public record ApiKeyCreated(UUID userId, UUID keyId) implements UserEvent {

    @Override
    public String type() {
        return "api-key.created";
    }
}
