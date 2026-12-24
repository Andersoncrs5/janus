package org.janus.modules.audit.application.service.record;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.record.Actor;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.modules.audit.port.in.record.IRecordAuditUseCase;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.json.JsonCodec;

import java.time.Clock;
import java.time.OffsetDateTime;

@ApplicationScoped
@RequiredArgsConstructor
public class RecordAuditUseCase implements IRecordAuditUseCase {

    private final AuditLogRepository repository;
    private final JsonCodec json;
    private final Clock clock;

    @Override
    @Transactional(Transactional.TxType.MANDATORY)
    public void execute(DomainEvent event, Provenance provenance) {
        repository.insert(AuditRecord.builder()
                .occurredAt(OffsetDateTime.now(clock))
                .event(event.type())
                .outcome(Outcome.SUCCESS)
                .actor(Actor.of(provenance))
                .subject(event.subject())
                .client(provenance.client())
                .traceId(provenance.traceId())
                .data(json.write(event))
                .build());
    }
}
