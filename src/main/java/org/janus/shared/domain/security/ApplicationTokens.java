package org.janus.shared.domain.security;

import java.util.Optional;

/**
 * Knows the access tokens with which applications act for themselves.
 */
public interface ApplicationTokens {

    /**
     * @return the application, if the token still works and is for the API of Janus
     */
    Optional<Caller> holderOf(String token);
}
