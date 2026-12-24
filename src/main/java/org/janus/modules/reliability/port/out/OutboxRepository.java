package org.janus.modules.reliability.port.out;

import org.janus.modules.reliability.domain.outbox.OutboxEvent;

import java.util.List;
import java.util.UUID;

public interface OutboxRepository {

    void insert(OutboxEvent event);

    /**
     * @return the events that wait for longer, in the order that they were written
     */
    List<OutboxEvent> findOldest(int limit);

    void delete(List<UUID> ids);
}
