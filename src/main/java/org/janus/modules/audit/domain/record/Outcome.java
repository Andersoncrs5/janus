package org.janus.modules.audit.domain.record;

public enum Outcome {
    SUCCESS,
    /**
     * Somebody did not get what they wanted.
     */
    REFUSED
}
