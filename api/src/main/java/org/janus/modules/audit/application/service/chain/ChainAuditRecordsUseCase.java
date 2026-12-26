package org.janus.modules.audit.application.service.chain;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.chain.ChainEnd;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.janus.modules.audit.port.in.chain.IChainAuditRecordsUseCase;
import org.janus.modules.audit.port.out.AuditChainRepository;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class ChainAuditRecordsUseCase implements IChainAuditRecordsUseCase {

    private static final String LOCK = "janus.audit-chain";
    private static final int BATCH = 1_000;

    private final AdvisoryLock lock;
    private final AuditChainRepository repository;
    private final ChainEnds ends;

    @Override
    @ResultTransaction
    public boolean execute() {
        if (!lock.tryAcquire(LOCK)) {
            return false;
        }
        List<SignedRecord> waiting = repository.findWaiting(BATCH);
        if (waiting.isEmpty()) {
            return false;
        }
        ChainPlace last = ends.find(ChainEnd.NEWEST).orElseGet(this::start);
        List<ChainedRecord> chained = new ArrayList<>(waiting.size());
        for (SignedRecord record : waiting) {
            chained.add(ChainedRecord.after(last, record));
            last = chained.getLast().place();
        }
        repository.saveAll(chained);
        ends.move(ChainEnd.NEWEST, last);
        return waiting.size() == BATCH;
    }

    /**
     * To go on from whatever record is the last one now would hide that others were removed.
     */
    private ChainPlace start() {
        if (repository.hasRecords()) {
            throw new IllegalStateException("The end of the audit log is not the one that the application left");
        }
        return ChainPlace.START;
    }
}
