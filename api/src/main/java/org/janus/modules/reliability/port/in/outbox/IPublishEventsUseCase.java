package org.janus.modules.reliability.port.in.outbox;

import org.janus.modules.reliability.domain.outbox.Published;

import java.util.Set;

public interface IPublishEventsUseCase {

    /**
     * Publishes the events that wait for longer, unless another instance is doing it.
     *
     * @param pausedTopics that had a problem a moment ago, so their events wait
     */
    Published execute(Set<String> pausedTopics);
}
