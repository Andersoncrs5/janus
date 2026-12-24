package org.janus.modules.apikey.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The key stops working soon.
 *
 * @param start how the key starts, so its owner knows which one it is
 */
public record ApiKeyExpiring(UUID userId, UUID keyId, String start, OffsetDateTime expiresAt) implements UserEvent {

    @Override
    public String type() {
        return "api-key.expiring";
    }
}
