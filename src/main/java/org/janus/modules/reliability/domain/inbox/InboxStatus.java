package org.janus.modules.reliability.domain.inbox;

public enum InboxStatus {

    /**
     * Janus did what the message asked for.
     */
    COMPLETED,

    /**
     * Janus did nothing, and an operator may still decide otherwise.
     */
    REFUSED
}
