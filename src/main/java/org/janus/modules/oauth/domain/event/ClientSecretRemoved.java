package org.janus.modules.oauth.domain.event;

import org.janus.shared.domain.event.DomainEvent;

import java.util.UUID;

/**
 * A secret of an application does not work anymore.
 */
public record ClientSecretRemoved(UUID id, UUID secretId) implements DomainEvent {

    @Override
    public String type() {
        return "oauth-client.secret-removed";
    }

    @Override
    public String subject() {
        return id.toString();
    }
}
