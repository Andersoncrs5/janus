package org.janus.modules.oauth.port.in.token;

import org.janus.shared.domain.security.Caller;

import java.util.Optional;

public interface IFindTokenHolderUseCase {

    /**
     * Tells who is behind an access token that an application got, while it is good.
     *
     * @param audience the API that somebody showed the token to
     * @return empty when the token is not for this API
     */
    Optional<Caller> execute(String token, String audience);
}
