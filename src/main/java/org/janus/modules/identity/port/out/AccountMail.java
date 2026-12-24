package org.janus.modules.identity.port.out;

/**
 * The e-mails about an account. They go once the transaction is over.
 */
public interface AccountMail {

    void resetPassword(String email, String token);

    void invite(String email, String token);

    void confirmEmail(String email, String token);
}
