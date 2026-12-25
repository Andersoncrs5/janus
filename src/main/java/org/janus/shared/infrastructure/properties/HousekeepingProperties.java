package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

@ConfigMapping(prefix = "janus.housekeeping")
public interface HousekeepingProperties {

    /**
     * How long to know who logged in, when and from where: the sessions, after they end, and the login attempts.
     */
    @WithDefault("P185D")
    Duration keepAccessRecordsFor();

    /**
     * How long to know what happened, and who did it: the records of the audit log.
     */
    @WithDefault("P730D")
    Duration keepAuditLogFor();

    /**
     * How long to know which commands came through Kafka, so that Janus does none of them twice.
     */
    @WithDefault("P30D")
    Duration keepInboxFor();

    /**
     * How long to know when each job ran, and what it did.
     */
    @WithDefault("P90D")
    Duration keepJobRunsFor();

    /**
     * How long what could not be delivered waits for an operator.
     */
    @WithDefault("P90D")
    Duration keepDeadLettersFor();

    /**
     * How long to know who asked for what.
     */
    @WithDefault("P30D")
    Duration keepRequestLogFor();
}
