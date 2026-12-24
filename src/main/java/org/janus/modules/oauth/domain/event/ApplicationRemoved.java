package org.janus.modules.oauth.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * The user, or an operator, took away what an application could have. Its tokens stopped working, and it has to ask
 * again.
 *
 * @param clientId of the application, as other systems know it
 */
public record ApplicationRemoved(UUID userId, String clientId) implements UserEvent {

    @Override
    public String type() {
        return "user.application-removed";
    }
}
