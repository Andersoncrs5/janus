package org.janus.modules.audit.port.in.record;

import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.record.AuditFilter;

import java.util.UUID;
import java.util.stream.Stream;

public interface IExportAuditRecordsUseCase {

    /**
     * Records the export, and then gives the records that have a place in the chain, the oldest first. They are read some
     * at a time, while somebody takes them from the stream.
     */
    Stream<ChainedRecord> execute(AuditFilter filter, UUID operatorId);
}
