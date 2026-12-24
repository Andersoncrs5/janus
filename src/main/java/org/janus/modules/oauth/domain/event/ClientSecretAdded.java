package org.janus.modules.oauth.domain.event;

import org.janus.shared.domain.event.DomainEvent;

import java.util.UUID;

/**
 * An application has a new secret.
 */
public record ClientSecretAdded(UUID id, UUID secretId) implements DomainEvent {

    @Override
    public String type() {
        return "oauth-client.secret-added";
    }

    @Override
    public String subject() {
        return id.toString();
    }
}
