package org.janus.modules.audit.adapter.in.schedule;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.port.in.chain.IForgetAuditRecordsUseCase;
import org.janus.shared.domain.job.Job;
import org.janus.shared.domain.job.JobReport;

@ApplicationScoped
@RequiredArgsConstructor
public class ForgetAuditRecordsJob implements Job {

    private final IForgetAuditRecordsUseCase forgetRecords;

    @Override
    public String name() {
        return "forget-audit-records";
    }

    @Override
    public String description() {
        return "Deletes the records of the audit log that are too old";
    }

    /**
     * Each part of the work is a transaction, so that none of them takes long.
     */
    @Override
    public JobReport run() {
        long total = 0;
        int forgotten;
        do {
            forgotten = forgetRecords.execute();
            total += forgotten;
        } while (forgotten > 0);
        return JobReport.done(total + " old records deleted");
    }
}
