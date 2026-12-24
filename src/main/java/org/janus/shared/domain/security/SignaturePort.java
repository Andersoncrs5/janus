package org.janus.shared.domain.security;

import jakarta.annotation.Nullable;

/**
 * Proves that the application wrote a text and that nobody changed it since. Only the application can tell, because only
 * it has the key.
 */
public interface SignaturePort {

    /**
     * @param purpose what the text is, so that its signature is worth nothing for a text of another kind
     */
    String sign(String text, String purpose);

    /**
     * @param signature may be anything, because it is kept where somebody could change it
     */
    boolean isRight(@Nullable String signature, String text, String purpose);
}
