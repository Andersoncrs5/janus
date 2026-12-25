package org.janus.shared.domain.exception;

import jakarta.annotation.Nullable;

/**
 * The database gave up a transaction, because it and another one got in the way of each other. Nothing is wrong with
 * it: it only has to run again, from the start.
 */
public class LostTransactionException extends UnavailableException {

    public LostTransactionException(String message, @Nullable Throwable cause) {
        super(message, cause);
    }
}
