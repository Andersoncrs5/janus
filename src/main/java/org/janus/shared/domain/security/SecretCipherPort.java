package org.janus.shared.domain.security;

/**
 * Encrypts the secrets that the application has to read again, before they are stored.
 */
public interface SecretCipherPort {

    /**
     * @param purpose what the secret is for. What was encrypted for one purpose is not decrypted for another.
     */
    String encrypt(String secret, String purpose);

    /**
     * @throws IllegalStateException when the text was changed, was encrypted for another purpose or with an unknown key
     */
    String decrypt(String encrypted, String purpose);
}
