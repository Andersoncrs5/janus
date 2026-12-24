package org.janus.modules.apikey.port.in.key;

import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

public interface IAuthenticateApiKeyUseCase {

    /**
     * @param text   what came in the request, which may be anything
     * @param client where the request comes from
     * @return who the key acts for, or why it does not work
     */
    Result<Caller> execute(String text, ClientInfo client);
}
