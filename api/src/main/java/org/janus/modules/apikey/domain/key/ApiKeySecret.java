package org.janus.modules.apikey.domain.key;

import org.janus.shared.domain.security.SecretForm;
import org.janus.shared.domain.security.SecretTokens;

import java.util.Optional;

/**
 * What a program proves who it is with. The tools that look for secrets in source code know it by {@code janus_}.
 */
public record ApiKeySecret(String text) {

    private static final String START = "janus_";
    private static final SecretForm FORM = new SecretForm(START);

    public static ApiKeySecret generate() {
        return new ApiKeySecret(FORM.generate());
    }

    /**
     * @return whether somebody sent the text as a key, and not as an access token. It may still be a wrong one
     */
    public static boolean looksLikeOne(String text) {
        return text.startsWith(START);
    }

    /**
     * @return nothing when the text cannot be a key, whatever keys there are
     */
    public static Optional<ApiKeySecret> parse(String text) {
        return FORM.matches(text) ? Optional.of(new ApiKeySecret(text)) : Optional.empty();
    }

    /**
     * @return enough to recognize the key, and not to use it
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
