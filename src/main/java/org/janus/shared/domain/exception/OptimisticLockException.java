package org.janus.shared.domain.exception;

/**
 * The row was changed or deleted after it was read.
 */
public class OptimisticLockException extends IllegalStateException {

    public OptimisticLockException(String message) {
        super(message);
    }
}
