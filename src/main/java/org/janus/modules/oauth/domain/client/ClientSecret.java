package org.janus.modules.oauth.domain.client;

import org.janus.shared.domain.security.SecretForm;
import org.janus.shared.domain.security.SecretTokens;

import java.util.Optional;

/**
 * What an application proves who it is with. The tools that look for secrets in source code know it by
 * {@code janus_client_}.
 */
public record ClientSecret(String text) {

    private static final SecretForm FORM = new SecretForm("janus_client_");

    public static ClientSecret generate() {
        return new ClientSecret(FORM.generate());
    }

    /**
     * @return nothing when the text cannot be a secret, whatever secrets there are
     */
    public static Optional<ClientSecret> parse(String text) {
        return FORM.matches(text) ? Optional.of(new ClientSecret(text)) : Optional.empty();
    }

    /**
     * @return enough to recognize the secret, and not to use it
     */
    public String start() {
        return FORM.startOf(text);
    }

    public String hash() {
        return SecretTokens.hash(text);
    }

    @Override
    public String toString() {
        return start() + "…";
    }
}
