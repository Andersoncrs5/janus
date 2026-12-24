package org.janus.support;

import org.janus.shared.domain.exception.DataIntegrityViolationException;

/**
 * Violations as the JDBC layer reports them.
 */
public final class Violations {

    private Violations() {
    }

    public static DataIntegrityViolationException violationOf(DataIntegrityViolationException.Kind kind, String constraint) {
        return new DataIntegrityViolationException(kind, constraint, null, "Violated " + constraint, null);
    }
}
