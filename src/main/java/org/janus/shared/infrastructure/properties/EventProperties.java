package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.util.Map;
import java.util.Optional;

@ConfigMapping(prefix = "janus.events")
public interface EventProperties {

    /**
     * Whether other systems are told, through Kafka, about what happens here.
     */
    boolean enabled();

    /**
     * Whether the events say the name and the e-mail of the users.
     */
    @WithDefault("true")
    boolean personalData();

    /**
     * Where the events go, by their kind: the part of the type before the dot.
     */
    Map<String, Topic> topics();

    /**
     * @param type of an event, such as {@code user.created}
     * @return empty when nobody wants the events like this
     */
    default Optional<String> topicOf(String type) {
        return Topic.of(topics(), type.substring(0, type.indexOf('.'))).filter(_ -> enabled());
    }
}
