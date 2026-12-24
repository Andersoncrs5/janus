package org.janus.modules.oauth.domain.event;

import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;

import java.util.UUID;

/**
 * @param id       who the application is for Janus
 * @param clientId who it is for the other systems
 */
public record OAuthClientChanged(UUID id, String clientId, Change change) implements DomainEvent {

    @Override
    public String type() {
        return change.of("oauth-client");
    }

    @Override
    public String subject() {
        return id.toString();
    }
}
