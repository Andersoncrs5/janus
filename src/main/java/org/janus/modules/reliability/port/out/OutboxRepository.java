package org.janus.modules.reliability.port.out;

import org.janus.modules.reliability.domain.outbox.OutboxEvent;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface OutboxRepository {

    void insert(OutboxEvent event);

    /**
     * @param pausedTopics whose events stay where they are
     * @return the events that wait for longer, in the order that they were written
     */
    List<OutboxEvent> findOldest(int limit, Set<String> pausedTopics);

    void delete(List<UUID> ids);

    /**
     * @return how many events wait
     */
    long count();
}
