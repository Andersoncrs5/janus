package org.janus.modules.identity.port.in.user;

import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

/**
 * Lets a user prove that they read the mailbox of their account.
 */
public interface IConfirmEmailUseCase {

    /**
     * Sends another link, if there is an active account that waits for it. Nobody hears whether there is one.
     */
    Result<Void> request(String email, ClientInfo client);

    Result<Void> complete(String token);
}
