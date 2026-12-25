package org.janus.shared.domain.exception;

import jakarta.annotation.Nullable;

/**
 * Somebody sent a text with a character that no database keeps, such as the one with the number zero. Nobody types it,
 * so it is always wrong, wherever it is.
 */
public class ImpossibleTextException extends IllegalArgumentException {

    public ImpossibleTextException(@Nullable Throwable cause) {
        super("The text has a character that the database does not keep", cause);
    }
}
