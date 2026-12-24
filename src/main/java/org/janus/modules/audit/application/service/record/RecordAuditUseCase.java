package org.janus.modules.audit.application.service.record;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.application.service.chain.RecordSignatures;
import org.janus.modules.audit.domain.record.Actor;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.modules.audit.port.in.record.IRecordAuditUseCase;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.Refusal;
import org.janus.shared.infrastructure.json.JsonCodec;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

@ApplicationScoped
@RequiredArgsConstructor
public class RecordAuditUseCase implements IRecordAuditUseCase {

    /**
     * What the database keeps. With more than that the signature would not fit what comes back.
     */
    private static final ChronoUnit PRECISION = ChronoUnit.MICROS;

    private final AuditLogRepository repository;
    private final RecordSignatures signatures;
    private final JsonCodec json;
    private final Clock clock;

    @Override
    @Transactional(Transactional.TxType.MANDATORY)
    public void execute(DomainEvent event, Provenance provenance) {
        insert(event.type(), Outcome.SUCCESS, event.subject(), event, provenance);
    }

    @Override
    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void execute(Refusal refusal, Provenance provenance) {
        insert(refusal.type(), Outcome.REFUSED, refusal.subject(), refusal, provenance);
    }

    private void insert(String type, Outcome outcome, @Nullable String subject, Object data, Provenance provenance) {
        repository.insert(signatures.sign(AuditRecord.builder()
                .occurredAt(OffsetDateTime.now(clock).truncatedTo(PRECISION))
                .event(type)
                .outcome(outcome)
                .actor(Actor.of(provenance))
                .subject(subject)
                .client(provenance.client())
                .traceId(provenance.traceId())
                .data(json.write(data))
                .build()));
    }
}
