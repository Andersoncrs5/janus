package org.janus.modules.reliability.port.in.outbox;

import org.janus.modules.reliability.domain.outbox.Published;

public interface IPublishEventsUseCase {

    /**
     * Publishes the events that wait for longer, unless another instance is doing it.
     */
    Published execute();
}
