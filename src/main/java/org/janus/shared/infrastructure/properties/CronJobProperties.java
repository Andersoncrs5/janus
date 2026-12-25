package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.ZoneId;
import java.util.Map;

@ConfigMapping(prefix = "janus.cron-jobs")
public interface CronJobProperties {

    /**
     * The time zone of the schedules.
     */
    @WithDefault("UTC")
    ZoneId timeZone();

    /**
     * What the history calls this instance.
     */
    @WithDefault("local")
    String instance();

    /**
     * When each job runs, by its name. The ones that are not here run only when an operator wants it.
     */
    Map<String, String> schedules();
}
