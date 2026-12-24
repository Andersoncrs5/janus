package org.janus.modules.audit.port.in.record;

import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.event.DomainEvent;

public interface IRecordAuditUseCase {

    /**
     * Records something that happened. The record only stays if the change does, and the change only if the record does.
     */
    void execute(DomainEvent event, Provenance provenance);
}
