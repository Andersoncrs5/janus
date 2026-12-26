package org.janus.shared.domain.exception;

/**
 * The database failed for a reason the caller cannot fix by changing the data.
 */
public class DataAccessException extends IllegalStateException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
