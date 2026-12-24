package org.janus.modules.authentication.port.in.session;

import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.shared.domain.result.Result;

import java.util.List;
import java.util.UUID;

public interface IManageSessionsUseCase {

    /**
     * @return the sessions that the user can go on with, the one used last first
     */
    List<SessionEntity> findActive(UUID userId);

    /**
     * Ends a session of the user.
     */
    Result<Void> end(UUID userId, UUID sessionId);

    /**
     * Ends the sessions of the user except one.
     *
     * @return how many ended
     */
    int endOthers(UUID userId, UUID keptSessionId);

    /**
     * @return how many ended
     */
    int endAll(UUID userId);
}
