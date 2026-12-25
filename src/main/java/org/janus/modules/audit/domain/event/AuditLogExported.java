package org.janus.modules.audit.domain.event;

import org.janus.shared.domain.event.InternalEvent;

import java.util.UUID;

/**
 * Somebody took records of the audit log away.
 */
public record AuditLogExported(UUID exportedBy) implements InternalEvent {

    @Override
    public String type() {
        return "audit-log.exported";
    }

    @Override
    public String subject() {
        return exportedBy.toString();
    }
}
