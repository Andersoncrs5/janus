package org.janus.modules.audit.application.dto.record;

import org.janus.modules.audit.domain.chain.IntegrityProblem;
import org.janus.modules.audit.domain.chain.IntegrityReport;

import java.util.List;

/**
 * @param records      how many records have a place in the chain
 * @param waiting      how many records get their place in a moment
 * @param lastPosition the place of the last record. Keep it with its hash to notice later when somebody cuts the log
 */
public record AuditIntegrityDTO(
        boolean isIntact,
        long records,
        long waiting,
        long lastPosition,
        String lastHash,
        List<IntegrityProblem> problems
) {

    public static AuditIntegrityDTO of(IntegrityReport report) {
        return new AuditIntegrityDTO(
                report.isIntact(),
                report.records(),
                report.waiting(),
                report.last().position(),
                report.last().hash(),
                report.problems());
    }
}
