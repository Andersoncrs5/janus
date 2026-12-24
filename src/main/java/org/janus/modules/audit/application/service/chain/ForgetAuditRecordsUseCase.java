package org.janus.modules.audit.application.service.chain;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.chain.ChainEnd;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.port.in.chain.IForgetAuditRecordsUseCase;
import org.janus.modules.audit.port.out.AuditChainRepository;
import org.janus.shared.infrastructure.properties.HousekeepingProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class ForgetAuditRecordsUseCase implements IForgetAuditRecordsUseCase {

    private static final int BATCH = 1_000;

    private final AuditChainRepository repository;
    private final ChainEnds ends;
    private final RecordSignatures signatures;
    private final HousekeepingProperties properties;
    private final Clock clock;

    @Override
    @Transactional
    public boolean execute() {
        OffsetDateTime limit = OffsetDateTime.now(clock).minus(properties.keepAuditLogFor());
        ChainPlace last = ends.find(ChainEnd.FORGOTTEN).orElse(ChainPlace.START);
        List<ChainedRecord> old = repository.findChained(last.position(), Long.MAX_VALUE, BATCH).stream()
                .takeWhile(record -> isOlderThan(limit, record) && isRight(record))
                .toList();
        if (old.isEmpty()) {
            return false;
        }
        ChainPlace forgotten = old.getLast().place();
        repository.deleteUpTo(forgotten.position());
        ends.move(ChainEnd.FORGOTTEN, forgotten);
        return old.size() == BATCH;
    }

    private static boolean isOlderThan(OffsetDateTime limit, ChainedRecord record) {
        return record.signed().record().occurredAt().isBefore(limit);
    }

    /**
     * Who changes the time of a record must not get it deleted, with the traces of the change.
     */
    private boolean isRight(ChainedRecord record) {
        return signatures.isRight(record.signed()) && record.hasRightHash();
    }
}
