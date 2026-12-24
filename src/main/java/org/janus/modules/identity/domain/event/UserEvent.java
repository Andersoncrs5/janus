package org.janus.modules.identity.domain.event;

import org.janus.shared.domain.event.DomainEvent;

import java.util.UUID;

/**
 * Something that happened to a user.
 */
public interface UserEvent extends DomainEvent {

    UUID userId();

    @Override
    default String subject() {
        return userId().toString();
    }
}
