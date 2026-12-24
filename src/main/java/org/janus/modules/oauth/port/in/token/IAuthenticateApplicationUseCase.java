package org.janus.modules.oauth.port.in.token;

import org.janus.shared.domain.security.Caller;

import java.util.Optional;

public interface IAuthenticateApplicationUseCase {
    /**
     * @return the application that acts for itself with the token and what it may do right now, or empty when the token
     * is of somebody else, is not valid, or the application may not have it anymore
     */
    Optional<Caller> execute(String token);
}
