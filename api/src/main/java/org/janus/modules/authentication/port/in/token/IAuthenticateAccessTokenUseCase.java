package org.janus.modules.authentication.port.in.token;

import org.janus.shared.domain.security.Caller;

import java.util.Optional;

public interface IAuthenticateAccessTokenUseCase {

    /**
     * @return who the token was issued to and what they may do right now, or empty when the token is not valid or its
     * session ended
     */
    Optional<Caller> execute(String token);
}
