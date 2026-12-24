package org.janus.modules.apikey.adapter.in.schedule;

import io.quarkiverse.shedlock.providers.jdbc.runtime.JdbcSchedulerLock;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.apikey.port.in.key.IWarnOfExpiringKeysUseCase;

@ApplicationScoped
@RequiredArgsConstructor
public class ApiKeyJobs {

    private final IWarnOfExpiringKeysUseCase warnOfExpiringKeys;

    @JdbcSchedulerLock
    @Scheduled(identity = "warn-of-expiring-api-keys", cron = "{janus.jobs.warn-of-expiring-api-keys}")
    void warnOfExpiringKeys() {
        warnOfExpiringKeys.execute();
    }
}
