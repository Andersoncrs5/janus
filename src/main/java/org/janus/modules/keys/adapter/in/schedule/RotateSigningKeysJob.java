package org.janus.modules.keys.adapter.in.schedule;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.port.in.key.IManageSigningKeysUseCase;
import org.janus.shared.domain.job.Job;
import org.janus.shared.domain.job.JobReport;

@ApplicationScoped
@RequiredArgsConstructor
public class RotateSigningKeysJob implements Job {

    private final IManageSigningKeysUseCase manageKeys;

    @Override
    public String name() {
        return "rotate-signing-keys";
    }

    @Override
    public String description() {
        return "Makes a new key for the tokens when the current one is too old";
    }

    @Override
    public JobReport run() {
        return JobReport.done(manageKeys.rotateWhenDue()
                ? "A new key signs the tokens"
                : "The current key goes on");
    }
}
