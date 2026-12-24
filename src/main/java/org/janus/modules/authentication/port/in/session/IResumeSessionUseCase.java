package org.janus.modules.authentication.port.in.session;

import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.shared.domain.client.ClientInfo;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

public interface IResumeSessionUseCase {

    /**
     * Goes on with a session where the user left it.
     *
     * @param idleTimeout for how long nobody may have used it
     * @return nothing when the session is over
     */
    Optional<OpenedSession> execute(UUID sessionId, Duration idleTimeout, ClientInfo client);

    /**
     * Looks at a session without using it.
     *
     * @return nothing when the session is over
     */
    Optional<OpenedSession> find(UUID sessionId);
}
