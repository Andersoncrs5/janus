package org.janus.modules.keys.adapter.in.schedule;

import io.quarkiverse.shedlock.providers.jdbc.runtime.JdbcSchedulerLock;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.port.in.key.IManageSigningKeysUseCase;

@ApplicationScoped
@RequiredArgsConstructor
public class SigningKeyJobs {

    private final IManageSigningKeysUseCase manageKeys;

    @JdbcSchedulerLock
    @Scheduled(identity = "rotate-signing-keys", cron = "{janus.jobs.rotate-signing-keys}")
    void rotateWhenDue() {
        manageKeys.rotateWhenDue();
    }
}
