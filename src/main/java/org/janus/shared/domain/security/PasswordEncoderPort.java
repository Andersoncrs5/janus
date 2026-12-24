package org.janus.shared.domain.security;

public interface PasswordEncoderPort {

    String encode(String password);

    boolean matches(String password, String hash);

    /**
     * @return whether the hash cost less than a new one, so it is easier to break
     */
    boolean isOutdated(String hash);
}
