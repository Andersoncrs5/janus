package org.janus.modules.reliability.port.in.outbox;

import org.janus.modules.reliability.application.dto.outbox.OutboxEventDTO;
import org.janus.modules.reliability.application.dto.outbox.OutboxFilterDTO;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IFindOutboxEventsUseCase {

    /**
     * @return them without what they say
     */
    Page<OutboxEventDTO> findAll(OutboxFilterDTO filter);

    /**
     * @return it with what it says, unless that is a secret
     */
    Result<OutboxEventDTO> findById(UUID id);
}
