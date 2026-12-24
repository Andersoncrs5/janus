package org.janus.modules.passkey.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

public record PasskeyRemoved(UUID userId, UUID passkeyId) implements UserEvent {

    @Override
    public String type() {
        return "user.passkey-removed";
    }
}
