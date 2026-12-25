package org.janus.modules.reliability.port.out;

import org.janus.modules.reliability.application.dto.outbox.OutboxFilterDTO;
import org.janus.modules.reliability.domain.outbox.OutboxEntry;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.OutboxStatus;
import org.janus.shared.domain.page.Page;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface OutboxRepository {

    void insert(OutboxEvent event);

    /**
     * Lets an event that was refused wait again, behind the others.
     */
    void insertAgain(OutboxEvent event);

    /**
     * @param pausedTopics whose events stay where they are
     * @return the events that wait for longer, in the order that they were written
     */
    List<OutboxEvent> findOldest(int limit, Set<String> pausedTopics);

    /**
     * Notes what became of these. Who needs the secrets in them has them now, so they are not here anymore.
     */
    void settle(List<UUID> ids, OutboxStatus status, OffsetDateTime now);

    Page<OutboxEntry> findAll(OutboxFilterDTO filter);

    Optional<OutboxEntry> findById(UUID id);

    /**
     * @return how many events wait
     */
    long count();
}
