package org.janus.shared.domain.exception;

import jakarta.annotation.Nullable;

/**
 * Janus cannot do something right now, but it may in a moment.
 */
public class UnavailableException extends IllegalStateException {

    public UnavailableException(String message, @Nullable Throwable cause) {
        super(message, cause);
    }
}
