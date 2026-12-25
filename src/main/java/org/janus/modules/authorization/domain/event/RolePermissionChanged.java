package org.janus.modules.authorization.domain.event;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;

import java.util.List;
import java.util.UUID;

/**
 * The users of a role can do something more, or less.
 *
 * @param changes what is not as it was, when the change is an update
 */
public record RolePermissionChanged(UUID roleId, UUID permissionId, Change change,
                                    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<FieldChange> changes)
        implements DomainEvent {

    public RolePermissionChanged(UUID roleId, UUID permissionId, Change change) {
        this(roleId, permissionId, change, List.of());
    }

    @Override
    public String type() {
        return change.of("role-permission");
    }

    @Override
    public String subject() {
        return roleId.toString();
    }
}
