package org.janus.modules.oauth.port.in.connection;

import java.util.UUID;

/**
 * Looks after the applications that act for a user.
 */
public interface IManageConnectedApplicationsUseCase {

    /**
     * Ends what every application got from the user, also the ones that go on without them. The user logs in to each
     * one again, and what they allowed stays allowed.
     */
    void endAll(UUID userId);
}
