package org.janus.modules.apikey.port.in.key;

import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.security.Caller;

import java.util.Optional;

public interface IAuthenticateApiKeyUseCase {

    /**
     * @param text   what came in the request, which may be anything
     * @param client where the request comes from
     * @return nothing when it is not a key that works
     */
    Optional<Caller> execute(String text, ClientInfo client);
}
