package org.janus.modules.oauth.port.in.connection;

import org.janus.modules.oauth.application.dto.connection.ConnectedApplicationDTO;
import org.janus.shared.domain.result.Result;

import java.util.List;
import java.util.UUID;

/**
 * Looks after the applications that may use the account of a user.
 */
public interface IManageConnectedApplicationsUseCase {

    /**
     * @return the applications that the user allowed, and the ones that the user is logged in to, by name
     */
    List<ConnectedApplicationDTO> find(UUID userId);

    /**
     * Takes away what an application may have. It has to ask the user again.
     */
    Result<Void> remove(UUID userId, UUID id);

    /**
     * Ends what every application got from the user, also the ones that go on without them. The user logs in to each
     * one again, and what they allowed stays allowed.
     */
    void endAll(UUID userId);

    /**
     * Ends what the applications got in a session that is over, except for what goes on without the user. All of them
     * hear about it.
     */
    void logOut(UUID sessionId);
}
