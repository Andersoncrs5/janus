package org.janus.modules.oauth.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.Set;
import java.util.UUID;

/**
 * The user let an application have what it asked for.
 *
 * @param clientId of the application, as other systems know it
 */
public record ApplicationAllowed(UUID userId, String clientId, Set<String> scopes) implements UserEvent {

    @Override
    public String type() {
        return "user.application-allowed";
    }
}
