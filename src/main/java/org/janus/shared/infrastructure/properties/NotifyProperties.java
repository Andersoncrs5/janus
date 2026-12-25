package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;

import java.util.Map;
import java.util.Optional;

/**
 * The system that reaches the users in place of Janus, if there is one.
 */
@ConfigMapping(prefix = "janus.notify")
public interface NotifyProperties {

    /**
     * Whether another system listens to the topics. Janus sends the e-mails itself otherwise.
     */
    boolean enabled();

    /**
     * Where the messages go, by their channel.
     */
    Map<String, Topic> channels();

    /**
     * @param type of a message, such as {@code notification.email}
     * @return empty when no other system wants the messages like this
     */
    default Optional<String> topicOf(String type) {
        return Topic.of(channels(), type.substring(type.indexOf('.') + 1)).filter(_ -> enabled());
    }
}
