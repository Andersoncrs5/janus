package org.janus.modules.authorization.domain.event;

import org.janus.shared.domain.event.DomainEvent;

import java.util.UUID;

/**
 * Nobody has the role because of the group anymore.
 */
public record GroupRoleTaken(UUID groupId, UUID roleId) implements DomainEvent {

    @Override
    public String type() {
        return "group.role-taken";
    }

    @Override
    public String subject() {
        return groupId.toString();
    }
}
