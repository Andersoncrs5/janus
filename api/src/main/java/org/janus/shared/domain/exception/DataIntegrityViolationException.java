package org.janus.shared.domain.exception;

import lombok.Getter;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The data sent to the database broke one of its rules.
 */
public class DataIntegrityViolationException extends RuntimeException {

    private static final Pattern CONSTRAINT = Pattern.compile("constraint \"([^\"]+)\"");

    public enum Kind {
        UNIQUE, FOREIGN_KEY, NOT_NULL, CHECK, INVALID, OTHER
    }

    @Getter
    private final Kind kind;
    private final String constraint;
    private final String column;

    public DataIntegrityViolationException(
            Kind kind, String constraint, String column, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
        this.constraint = constraint;
        this.column = column;
    }

    public DataIntegrityViolationException(String message) {
        this(message, null);
    }

    public DataIntegrityViolationException(String message, Throwable cause) {
        this(Kind.OTHER, constraintIn(message, cause), null, message, cause);
    }

    /**
     * Name of the violated constraint, or of the unique index.
     */
    public Optional<String> getConstraint() {
        return Optional.ofNullable(constraint);
    }

    public Optional<String> getColumn() {
        return Optional.ofNullable(column);
    }

    private static String constraintIn(String message, Throwable cause) {
        Matcher matcher = CONSTRAINT.matcher(message + " " + (cause == null ? "" : cause.getMessage()));
        return matcher.find() ? matcher.group(1) : null;
    }
}
