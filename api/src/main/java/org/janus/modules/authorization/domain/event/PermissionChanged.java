package org.janus.modules.authorization.domain.event;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;

import java.util.List;
import java.util.UUID;

/**
 * @param changes what is not as it was, when the change is an update
 */
public record PermissionChanged(UUID permissionId, Change change,
                                @JsonInclude(JsonInclude.Include.NON_EMPTY) List<FieldChange> changes)
        implements DomainEvent {

    public PermissionChanged(UUID permissionId, Change change) {
        this(permissionId, change, List.of());
    }

    @Override
    public String type() {
        return change.of("permission");
    }

    @Override
    public String subject() {
        return permissionId.toString();
    }
}
