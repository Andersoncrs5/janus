package org.janus.modules.reliability.port.out;

import org.janus.modules.reliability.application.dto.inbox.InboxFilterDTO;
import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.shared.domain.page.Page;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface InboxRepository {

    /**
     * Waits for whoever is inserting the same message now.
     *
     * @return whether the message is here for the first time
     */
    boolean insert(InboxMessage message);

    /**
     * Saves what became of the message since then.
     */
    void update(InboxMessage message);

    /**
     * @return the message, if Janus wants to try it again
     */
    Optional<InboxMessage> findWaiting(UUID senderId, String messageId);

    /**
     * The same, and nobody else changes it until the end of the transaction.
     */
    Optional<InboxMessage> findWaitingForUpdate(UUID senderId, String messageId);

    /**
     * @param before when the one came that asks
     * @return how often the ones in front of it had to wait at most, zero when there is none
     */
    int mostWaitsInFront(String keyHash, OffsetDateTime before);

    void complete(UUID id, UUID resultId);

    Optional<InboxMessage> findById(UUID id);

    /**
     * @return the ones that match, the last ones first
     */
    Page<InboxMessage> findAll(InboxFilterDTO filter);
}
