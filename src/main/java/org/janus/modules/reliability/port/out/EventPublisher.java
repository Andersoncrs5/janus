package org.janus.modules.reliability.port.out;

import org.janus.modules.reliability.domain.outbox.OutboxEvent;

import java.util.List;

public interface EventPublisher {

    /**
     * Sends the events in the given order and waits until they are safe.
     *
     * @return how many are, counting from the first. The others have to go again
     */
    int publish(List<OutboxEvent> events);
}
