package org.janus.modules.audit.port.out;

import jakarta.annotation.Nullable;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.AuditRecord;

import java.util.List;

public interface AuditLogRepository {

    void insert(SignedRecord record);

    /**
     * @param before the id of the last record that the reader already has, {@code null} to start with the newest one
     * @return the newest records first
     */
    List<AuditRecord> find(AuditFilter filter, @Nullable Long before, int limit);

    /**
     * @param after the place of the last record that the reader already has, zero to start with the first one
     * @return the records that have a place, in the order of their places
     */
    List<ChainedRecord> findInOrder(AuditFilter filter, long after, int limit);
}
