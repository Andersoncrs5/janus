package org.janus.modules.reliability.port.out;

import org.janus.modules.reliability.application.dto.deadletter.DeadLetterFilterDTO;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.page.Page;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeadLetterRepository {

    /**
     * Replaces the letter with the same id, if something died again.
     */
    void insert(DeadLetter letter);

    Optional<DeadLetter> findById(UUID id);

    /**
     * Takes the letter away, so that only one operator does something with it.
     */
    Optional<DeadLetter> findForUpdate(UUID id);

    /**
     * @return the ones that match, the last ones first
     */
    Page<DeadLetter> findAll(DeadLetterFilterDTO filter);

    /**
     * @return the letters that started to wait first
     */
    List<UUID> findOldest(String queue, int limit);
}
