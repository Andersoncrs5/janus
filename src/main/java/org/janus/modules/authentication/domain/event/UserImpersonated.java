package org.janus.modules.authentication.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * An operator acts as the user from now on. The user did not log in.
 */
public record UserImpersonated(UUID userId, UUID sessionId, String reason) implements UserEvent {

    @Override
    public String type() {
        return "session.impersonated";
    }
}
