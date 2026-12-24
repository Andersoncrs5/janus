package org.janus.modules.audit.application.dto.record;

import org.janus.modules.audit.domain.record.AuditPage;

import java.util.List;

/**
 * @param next what to send as {@code before} to get the records that come after these, {@code null} when there are none
 */
public record AuditPageDTO(List<AuditRecordDTO> content, Long next) {

    public static AuditPageDTO of(AuditPage page) {
        return new AuditPageDTO(page.records().stream().map(AuditRecordDTO::of).toList(), page.next());
    }
}
