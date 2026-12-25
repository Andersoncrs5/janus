package org.janus.modules.job.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.port.in.IRunDueJobsUseCase;
import org.janus.shared.infrastructure.background.Background;

import java.util.Optional;

@ApplicationScoped
@RequiredArgsConstructor
public class RunDueJobsUseCase implements IRunDueJobsUseCase {

    private final JobStarter starter;
    private final JobRunner runner;
    private final JobArchive archive;
    private final Background background;

    @Override
    public void execute() {
        runner.showSignOfLife();
        archive.loseTheOnesOfTheGone();
        for (Optional<JobRun> next = starter.startNext(); next.isPresent(); next = starter.startNext()) {
            JobRun run = next.get();
            background.run(() -> runner.run(run));
        }
    }
}
