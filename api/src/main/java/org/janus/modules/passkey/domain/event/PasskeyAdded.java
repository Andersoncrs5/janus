package org.janus.modules.passkey.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * The user, or who got into the account, has another way to log in.
 */
public record PasskeyAdded(UUID userId, UUID passkeyId) implements UserEvent {

    @Override
    public String type() {
        return "user.passkey-added";
    }
}
