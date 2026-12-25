package org.janus.modules.reliability.port.out;

import org.janus.modules.reliability.application.dto.inbox.InboxFilterDTO;
import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.shared.domain.page.Page;

import java.util.Optional;
import java.util.UUID;

public interface InboxRepository {

    /**
     * Waits for whoever is inserting the same message now.
     *
     * @return whether the message is here for the first time
     */
    boolean insert(InboxMessage message);

    void complete(UUID id, UUID resultId);

    Optional<InboxMessage> findById(UUID id);

    /**
     * @return the ones that match, the last ones first
     */
    Page<InboxMessage> findAll(InboxFilterDTO filter);
}
