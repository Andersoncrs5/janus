package org.janus.shared.domain.exception;

import org.jspecify.annotations.Nullable;

/**
 * The connection to the database broke, and the transaction with it. Another connection may work.
 */
public class LostConnectionException extends LostTransactionException {

    public LostConnectionException(String message, @Nullable Throwable cause) {
        super(message, cause);
    }
}
