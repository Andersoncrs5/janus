package org.janus.modules.audit.domain.chain;

/**
 * The places that tell whether records are missing before the first one or after the last one.
 */
public enum ChainEnd {
    /**
     * The last record that is gone because it was too old.
     */
    FORGOTTEN,
    /**
     * The last record that got a place.
     */
    NEWEST
}
