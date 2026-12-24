package org.janus.modules.audit.adapter.in.event;

import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.interceptor.Interceptor;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.port.in.record.IRecordAuditUseCase;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.Refusal;
import org.janus.shared.infrastructure.web.CurrentProvenance;

@ApplicationScoped
@RequiredArgsConstructor
public class AuditedEvents {

    private final IRecordAuditUseCase recordAudit;
    private final CurrentProvenance currentProvenance;

    /**
     * Comes before the observers that react to the event, which may fire others: the cause goes before the effect.
     */
    void record(@Observes @Priority(Interceptor.Priority.APPLICATION) DomainEvent event) {
        recordAudit.execute(event, currentProvenance.get());
    }

    void record(@Observes Refusal refusal) {
        recordAudit.execute(refusal, currentProvenance.get());
    }
}
