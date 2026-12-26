package org.janus.modules.reliability.port.out;

import org.janus.modules.reliability.domain.outbox.OutboxEvent;

import java.util.List;
import java.util.Map;

public interface EventPublisher {

    /**
     * Sends the events, in the given order for each topic, and waits until they are safe.
     *
     * @return what became of them. The ones that it does not name have to go again, before the ones after them in the
     * same topic
     */
    Answer publish(List<OutboxEvent> events);

    /**
     * @param refused the events that nobody will ever take as they are, and why
     */
    record Answer(List<OutboxEvent> taken, Map<OutboxEvent, String> refused) {
    }
}
