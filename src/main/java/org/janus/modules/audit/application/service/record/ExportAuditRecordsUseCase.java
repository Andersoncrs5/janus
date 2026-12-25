package org.janus.modules.audit.application.service.record;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.event.AuditLogExported;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.port.in.record.IExportAuditRecordsUseCase;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.Stream;

@ApplicationScoped
@RequiredArgsConstructor
public class ExportAuditRecordsUseCase implements IExportAuditRecordsUseCase {

    private static final int BATCH = 1_000;

    private final AuditLogRepository repository;
    private final Event<DomainEvent> events;
    private final Clock clock;

    /**
     * The transaction ends before the stream is read, so a slow reader does not keep it open.
     */
    @Override
    @ResultTransaction
    public Stream<ChainedRecord> execute(AuditFilter filter, Caller operator) {
        events.fire(new AuditLogExported(operator.id()));
        AuditFilter untilNow = filter.to() == null
                ? filter.toBuilder().to(OffsetDateTime.now(clock)).build()
                : filter;
        return Stream.iterate(
                        repository.findInOrder(untilNow, 0, BATCH),
                        page -> !page.isEmpty(),
                        page -> after(page, untilNow))
                .flatMap(List::stream);
    }

    private List<ChainedRecord> after(List<ChainedRecord> page, AuditFilter filter) {
        return page.size() < BATCH
                ? List.of()
                : repository.findInOrder(filter, page.getLast().place().position(), BATCH);
    }
}
