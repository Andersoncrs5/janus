package org.janus.shared.infrastructure.properties;

import java.util.Map;
import java.util.Optional;

/**
 * A topic of Kafka, which the operator may rename or turn off.
 */
public interface Topic {

    boolean enabled();

    String name();

    /**
     * @return the name of a topic, empty when it is turned off or there is none
     */
    static Optional<String> of(Map<String, Topic> topics, String key) {
        return Optional.ofNullable(topics.get(key)).filter(Topic::enabled).map(Topic::name);
    }
}
