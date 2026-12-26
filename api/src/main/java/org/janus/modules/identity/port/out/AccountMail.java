package org.janus.modules.identity.port.out;

import java.util.UUID;

/**
 * The e-mails about an account. They go once the transaction is over.
 */
public interface AccountMail {

    void resetPassword(UUID userId, String email, String token);

    void invite(UUID userId, String email, String token);

    void confirmEmail(UUID userId, String email, String token);

    void confirmNewEmail(UUID userId, String email, String token);

    /**
     * @param previousEmail the address that the account does not have anymore
     */
    void emailChanged(UUID userId, String previousEmail);
}
