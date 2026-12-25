package org.janus.modules.apikey.adapter.in.schedule;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.apikey.port.in.key.IWarnOfExpiringKeysUseCase;
import org.janus.shared.domain.job.Job;
import org.janus.shared.domain.job.JobReport;

@ApplicationScoped
@RequiredArgsConstructor
public class WarnOfExpiringApiKeysJob implements Job {

    private final IWarnOfExpiringKeysUseCase warnOfExpiringKeys;

    @Override
    public String name() {
        return "warn-of-expiring-api-keys";
    }

    @Override
    public String description() {
        return "Tells the owners of API keys that these stop working soon";
    }

    @Override
    public JobReport run() {
        return JobReport.done(warnOfExpiringKeys.execute() + " keys stop working soon");
    }
}
