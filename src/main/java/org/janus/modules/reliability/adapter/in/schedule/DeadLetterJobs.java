package org.janus.modules.reliability.adapter.in.schedule;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.port.in.deadletter.IWarnOfDeadLettersUseCase;

@ApplicationScoped
@RequiredArgsConstructor
public class DeadLetterJobs {

    private final IWarnOfDeadLettersUseCase warnOfDeadLetters;

    @Scheduled(identity = "warn-of-dead-letters", every = "{janus.jobs.warn-of-dead-letters-every}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void warn() {
        warnOfDeadLetters.execute();
    }
}
