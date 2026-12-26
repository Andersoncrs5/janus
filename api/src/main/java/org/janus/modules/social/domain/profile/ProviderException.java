package org.janus.modules.social.domain.profile;

import jakarta.annotation.Nullable;
import lombok.Getter;

/**
 * A provider did not say who somebody is.
 */
@Getter
public class ProviderException extends RuntimeException {

    public enum Kind {
        /**
         * It does not answer, or has a problem of its own.
         */
        UNAVAILABLE,
        /**
         * It said no, or something that Janus does not believe.
         */
        REFUSED
    }

    private final Kind kind;

    /**
     * @param message for the log. It has no secrets
     */
    public ProviderException(Kind kind, String message, @Nullable Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }
}
