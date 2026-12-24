package org.janus.modules.audit.domain.chain;

/**
 * Something that nobody but the application should do to the audit log, and that happened to it.
 *
 * @param from the first place where it happened
 * @param to   the last one
 */
public record IntegrityProblem(Kind kind, long from, long to) {

    public enum Kind {
        /** The records are not there anymore. */
        MISSING,
        /** The records do not say what the application wrote, or the application did not write them. */
        CHANGED,
        /** The log does not end where the application left it, so any of its last records may be missing. */
        END_CHANGED
    }

    @Override
    public String toString() {
        return kind + " " + from + (from == to ? "" : " to " + to);
    }
}
