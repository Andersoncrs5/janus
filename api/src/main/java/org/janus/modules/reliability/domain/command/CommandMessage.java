package org.janus.modules.reliability.domain.command;

import jakarta.annotation.Nullable;

/**
 * What came from Kafka.
 *
 * @param key     what has to stay in order, such as the e-mail of a user
 * @param content a CloudEvent in JSON if all is well
 * @param waits   how often it waited for another attempt until now
 */
public record CommandMessage(@Nullable String key, @Nullable String content, int waits) {
}
