package org.janus.modules.reliability.domain.outbox;

/**
 * How much of what was waiting is now published.
 */
public enum Published {

    ALL,

    /**
     * Others may still be waiting.
     */
    SOME,

    /**
     * The broker did not take an event, which has to go again later, before the ones after it.
     */
    STUCK
}
