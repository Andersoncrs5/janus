package org.janus.modules.audit.domain.chain;

import jakarta.annotation.Nullable;
import org.janus.modules.audit.domain.record.AuditRecord;

/**
 * @param signature proves that the application wrote the record. When somebody else did it is wrong or {@code null}
 */
public record SignedRecord(AuditRecord record, @Nullable String signature) {
}
