package org.janus.modules.oauth.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.Set;
import java.util.UUID;

/**
 * The user logged in to an application.
 *
 * @param clientId of the application, as other systems know it
 * @param scopes   what the application got
 */
public record ApplicationOpened(
        UUID userId, String clientId, UUID sessionId, Set<String> scopes) implements UserEvent {

    @Override
    public String type() {
        return "user.application-opened";
    }
}
