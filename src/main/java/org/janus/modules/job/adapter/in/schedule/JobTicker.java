package org.janus.modules.job.adapter.in.schedule;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.job.port.in.IRunDueJobsUseCase;

@ApplicationScoped
@RequiredArgsConstructor
public class JobTicker {

    private final IRunDueJobsUseCase runDueJobs;

    @Scheduled(identity = "look-for-due-jobs", every = "{janus.jobs.look-for-due-jobs-every}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void tick() {
        runDueJobs.execute();
    }
}
