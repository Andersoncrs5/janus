package org.janus.modules.notification.adapter.in.schedule;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.notification.port.in.email.ISendEmailsUseCase;

@ApplicationScoped
@RequiredArgsConstructor
public class EmailJobs {

    private final ISendEmailsUseCase sendEmails;

    @Scheduled(identity = "send-emails", every = "{janus.jobs.send-emails-every}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void sendEmails() {
        sendEmails.execute();
    }
}
