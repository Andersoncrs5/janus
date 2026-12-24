package org.janus.modules.apikey.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * The program with this key cannot act for the user anymore.
 */
public record ApiKeyRevoked(UUID userId, UUID keyId) implements UserEvent {

    @Override
    public String type() {
        return "api-key.revoked";
    }
}
