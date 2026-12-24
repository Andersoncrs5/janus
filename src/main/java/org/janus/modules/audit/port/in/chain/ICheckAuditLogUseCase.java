package org.janus.modules.audit.port.in.chain;

import org.janus.modules.audit.domain.chain.IntegrityReport;

public interface ICheckAuditLogUseCase {

    /**
     * Reads the whole log to find whether somebody changed, added or removed records.
     */
    IntegrityReport execute();
}
