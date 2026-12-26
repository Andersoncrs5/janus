package org.janus.modules.authentication.port.in.session;

import org.janus.modules.authentication.application.dto.session.SessionFilterDTO;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

/**
 * What an operator does with the sessions of other users.
 */
public interface IAdministerSessionsUseCase {

    Page<SessionEntity> find(SessionFilterDTO filter);

    Result<SessionEntity> findById(UUID sessionId);

    Result<Void> end(UUID sessionId, Caller operator);

    /**
     * @return how many ended
     */
    Result<Integer> endAll(UUID userId, Caller operator);
}
