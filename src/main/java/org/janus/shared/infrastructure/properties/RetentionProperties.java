package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import org.janus.shared.domain.retention.History;

import java.time.Duration;
import java.util.Map;

@ConfigMapping(prefix = "janus.retention")
public interface RetentionProperties {

    /**
     * No log goes away before this, whatever the other settings or an operator say. The six months from March to
     * August have 184 days, and no others have more.
     */
    @WithDefault("P184D")
    Duration keepLogsAtLeast();

    /**
     * How long each history stays until an operator chooses something else at {@code /v1/retention}.
     */
    Map<History, Settings> histories();

    interface Settings {

        /**
         * Whether what is old may go away. Otherwise all of it stays, and the database grows.
         */
        @WithDefault("true")
        boolean deleteOld();

        /**
         * How long it stays before that.
         */
        Duration keepFor();
    }
}
