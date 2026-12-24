package org.janus.modules.audit.application.dto.record;

import org.janus.modules.audit.domain.record.AuditPage;
import org.janus.modules.audit.domain.record.AuditRecord;

import java.util.List;
import java.util.function.Function;

/**
 * @param next what to send as {@code before} to get the records that come after these, {@code null} when there are none
 */
public record AuditPageDTO<T>(List<T> content, Long next) {

    public static <T> AuditPageDTO<T> of(AuditPage page, Function<AuditRecord, T> mapper) {
        return new AuditPageDTO<>(page.records().stream().map(mapper).toList(), page.next());
    }
}
