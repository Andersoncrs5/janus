package org.janus.modules.reliability.port.out;

import org.janus.modules.reliability.domain.outbox.OutboxEvent;

import java.util.List;

public interface EventPublisher {

    /**
     * Sends the events, in the given order for each topic, and waits until they are safe.
     *
     * @return the ones that are. The others have to go again, before the ones after them in the same topic
     */
    List<OutboxEvent> publish(List<OutboxEvent> events);
}
