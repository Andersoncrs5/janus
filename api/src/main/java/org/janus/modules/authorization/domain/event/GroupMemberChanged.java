package org.janus.modules.authorization.domain.event;

import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;

import java.util.UUID;

/**
 * A user is in a group more, or less, and has its roles or not.
 */
public record GroupMemberChanged(UUID userId, UUID groupId, Change change) implements DomainEvent {

    @Override
    public String type() {
        return change.of("group-member");
    }

    @Override
    public String subject() {
        return userId.toString();
    }
}
