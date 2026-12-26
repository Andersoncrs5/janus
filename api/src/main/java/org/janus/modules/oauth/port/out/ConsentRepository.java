package org.janus.modules.oauth.port.out;

import org.janus.modules.oauth.domain.login.Consent;

import java.util.List;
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

    List<Consent> findByUserId(UUID userId);

    /**
     * @return whether there was something
     */
    boolean delete(UUID userId, UUID clientId);
}
