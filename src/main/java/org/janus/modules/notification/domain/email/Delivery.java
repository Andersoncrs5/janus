package org.janus.modules.notification.domain.email;

/**
 * How an attempt to send an e-mail went.
 */
public enum Delivery {

    SENT,

    /**
     * Something is wrong now. It is worth to try later.
     */
    FAILED,

    /**
     * The mail server does not want this e-mail, for example because the mailbox does not exist, and never will.
     */
    REFUSED
}
