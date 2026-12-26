package org.janus.modules.authorization.domain.event;

import org.janus.shared.domain.event.DomainEvent;

import java.util.UUID;

/**
 * Everybody in the group has a role more.
 */
public record GroupRoleGiven(UUID groupId, UUID roleId) implements DomainEvent {

    @Override
    public String type() {
        return "group.role-given";
    }

    @Override
    public String subject() {
        return groupId.toString();
    }
}
