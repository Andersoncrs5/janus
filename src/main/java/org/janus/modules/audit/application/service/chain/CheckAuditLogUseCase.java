package org.janus.modules.audit.application.service.chain;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.chain.ChainCheck;
import org.janus.modules.audit.domain.chain.ChainEnd;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.chain.IntegrityReport;
import org.janus.modules.audit.port.in.chain.ICheckAuditLogUseCase;
import org.janus.modules.audit.port.out.AuditChainRepository;

import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class CheckAuditLogUseCase implements ICheckAuditLogUseCase {

    private static final int BATCH = 1_000;

    private final AuditChainRepository repository;
    private final ChainEnds ends;
    private final RecordSignatures signatures;

    /**
     * It is not one transaction, because it may take long. What the application does meanwhile is no problem: it only
     * adds records after the end, and says up to where it removed old ones.
     */
    @Override
    public IntegrityReport execute() {
        ChainPlace newest = ends.find(ChainEnd.NEWEST).orElse(null);
        long end = newest == null ? Long.MAX_VALUE : newest.position();
        ChainCheck check = new ChainCheck(forgotten(), signatures::isRight);
        List<ChainedRecord> batch;
        do {
            batch = repository.findChained(check.last().position(), end, BATCH);
            batch.forEach(check::add);
        } while (batch.size() == BATCH);
        check.end(newest);
        check.forget(forgotten());
        return new IntegrityReport(check.records(), repository.countWaiting(), check.last(), check.problems());
    }

    private ChainPlace forgotten() {
        return ends.find(ChainEnd.FORGOTTEN).orElse(ChainPlace.START);
    }
}
