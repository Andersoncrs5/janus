package org.janus.modules.authorization.domain.event;

import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;

import java.util.UUID;

public record RoleChanged(UUID roleId, Change change) implements DomainEvent {

    @Override
    public String type() {
        return change.of("role");
    }

    @Override
    public String subject() {
        return roleId.toString();
    }
}
