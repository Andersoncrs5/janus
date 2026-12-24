package org.janus.modules.oauth.port.out;

import java.util.Set;
import java.util.UUID;

/**
 * What the users let the applications have.
 */
public interface ConsentRepository {

    /**
     * @return nothing when nobody asked the user yet
     */
    Set<String> scopesOf(UUID userId, UUID clientId);

    /**
     * Adds these scopes to the ones that the application may already have.
     */
    void add(UUID userId, UUID clientId, Set<String> scopes);
}
