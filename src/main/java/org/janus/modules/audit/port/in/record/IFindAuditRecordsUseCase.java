package org.janus.modules.audit.port.in.record;

import jakarta.annotation.Nullable;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.AuditPage;

public interface IFindAuditRecordsUseCase {

    /**
     * Finds the newest records first. It does not count them, because there may be millions.
     *
     * @param before what the page before gave as next, {@code null} for the first page
     */
    AuditPage execute(AuditFilter filter, @Nullable Long before, int size);
}
