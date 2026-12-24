package org.janus.modules.authentication.port.in.session;

import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.shared.domain.client.ClientInfo;

import java.util.Optional;
import java.util.UUID;

public interface IResumeSessionUseCase {

    /**
     * Goes on with a session where the user left it.
     *
     * @return nothing when the session is over
     */
    Optional<OpenedSession> execute(UUID sessionId, ClientInfo client);

    /**
     * Looks at a session without using it.
     *
     * @return nothing when the session is over
     */
    Optional<OpenedSession> find(UUID sessionId);

    /**
     * Keeps a session from going idle because an application of the user uses it.
     */
    void keepAlive(UUID sessionId);
}
