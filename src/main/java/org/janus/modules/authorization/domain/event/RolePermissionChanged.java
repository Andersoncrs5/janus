package org.janus.modules.authorization.domain.event;

import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;

import java.util.UUID;

/**
 * The users of a role can do something more, or less.
 */
public record RolePermissionChanged(UUID roleId, UUID permissionId, Change change) implements DomainEvent {

    @Override
    public String type() {
        return change.of("role-permission");
    }

    @Override
    public String subject() {
        return roleId.toString();
    }
}
