package org.janus.modules.audit.adapter.in.event;

import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.interceptor.Interceptor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.audit.port.in.record.IRecordAuditUseCase;
import org.janus.modules.audit.port.in.record.ITellAuditStoriesUseCase;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.Refusal;
import org.janus.shared.infrastructure.web.CurrentProvenance;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class AuditedEvents {

    private final IRecordAuditUseCase recordAudit;
    private final CurrentProvenance currentProvenance;
    private final ITellAuditStoriesUseCase stories;

    /**
     * Comes before the observers that react to the event, which may fire others: the cause goes before the effect.
     */
    void record(@Observes @Priority(Interceptor.Priority.APPLICATION) DomainEvent event) {
        recordAudit.execute(event, currentProvenance.get());
    }

    void record(@Observes Refusal refusal) {
        recordAudit.execute(refusal, currentProvenance.get());
        log.warn(stories.tell(refusal, currentProvenance.get()));
    }

    /**
     * What a transaction undoes did not happen.
     */
    void log(@Observes(during = TransactionPhase.AFTER_SUCCESS) DomainEvent event) {
        log.info(stories.tell(event, currentProvenance.get()));
    }
}
