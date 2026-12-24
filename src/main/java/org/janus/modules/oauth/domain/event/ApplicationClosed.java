package org.janus.modules.oauth.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * An application gave up what it got from the user, as many do when the user logs out of them.
 *
 * @param clientId of the application, as other systems know it
 */
public record ApplicationClosed(UUID userId, String clientId) implements UserEvent {

    @Override
    public String type() {
        return "user.application-closed";
    }
}
