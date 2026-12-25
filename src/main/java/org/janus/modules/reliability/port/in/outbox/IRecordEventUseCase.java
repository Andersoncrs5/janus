package org.janus.modules.reliability.port.in.outbox;

import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.event.DomainEvent;

public interface IRecordEventUseCase {

    /**
     * Keeps an event until it is published, if the application publishes them. It must run in the transaction of the
     * change that the event tells about, so that there is never one without the other.
     */
    void execute(DomainEvent event, Provenance provenance);
}
