package org.janus.modules.authorization.domain.event;

import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;

import java.util.UUID;

/**
 * A user has a role more, or less.
 */
public record UserRoleChanged(UUID userId, UUID roleId, Change change) implements DomainEvent {

    @Override
    public String type() {
        return change.of("user-role");
    }

    @Override
    public String subject() {
        return userId.toString();
    }
}
