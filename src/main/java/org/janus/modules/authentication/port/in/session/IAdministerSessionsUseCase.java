package org.janus.modules.authentication.port.in.session;

import org.janus.modules.authentication.application.dto.session.SessionFilterDTO;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

/**
 * What an operator does with the sessions of other users.
 */
public interface IAdministerSessionsUseCase {

    Page<SessionEntity> find(SessionFilterDTO filter);

    Result<Void> end(UUID sessionId, UUID operatorId);

    /**
     * @return how many ended
     */
    Result<Integer> endAll(UUID userId, UUID operatorId);
}
