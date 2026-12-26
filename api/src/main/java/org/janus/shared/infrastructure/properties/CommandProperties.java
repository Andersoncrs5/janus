package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;

import java.util.List;

/**
 * Where the commands of applications come from, and where they go when Janus cannot do them.
 */
@ConfigMapping(prefix = "janus.commands")
public interface CommandProperties {

    String topic();

    /**
     * Where a command waits for another attempt: first in the first one. Each name ends with the milliseconds.
     */
    List<String> retryTopics();

    String deadLetterTopic();
}
