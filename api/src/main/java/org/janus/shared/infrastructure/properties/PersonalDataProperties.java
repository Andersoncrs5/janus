package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

/**
 * What the users can do with what Janus knows about them.
 */
@ConfigMapping(prefix = "janus.personal-data")
public interface PersonalDataProperties {

    /**
     * How long Janus still knows who a deleted user was, unless somebody asks to be forgotten at once.
     */
    @WithDefault("P30D")
    Duration eraseDeletedUsersAfter();

    /**
     * How many rows of each kind a copy has at most, the last ones.
     */
    @WithDefault("10000")
    int rowsPerCopy();
}
