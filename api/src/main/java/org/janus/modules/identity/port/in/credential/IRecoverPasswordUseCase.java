package org.janus.modules.identity.port.in.credential;

import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

/**
 * Lets a user who forgot the password choose another one, with a link that goes to their e-mail.
 */
public interface IRecoverPasswordUseCase {

    /**
     * Sends the link, if there is an active account with the e-mail. Nobody hears whether there is one.
     */
    Result<Void> request(String email, ClientInfo client);

    Result<Void> complete(String token, String password);
}
