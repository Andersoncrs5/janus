package org.janus.modules.oauth.adapter.in.schedule;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.port.in.logout.ISendLogoutNoticesUseCase;

@ApplicationScoped
@RequiredArgsConstructor
public class LogoutJobs {

    private final ISendLogoutNoticesUseCase sendNotices;

    @Scheduled(identity = "send-logout-notices", every = "{janus.jobs.send-logout-notices-every}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void sendLogoutNotices() {
        sendNotices.execute();
    }
}
