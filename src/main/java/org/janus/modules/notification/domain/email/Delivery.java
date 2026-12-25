package org.janus.modules.notification.domain.email;

import jakarta.annotation.Nullable;

/**
 * How an attempt to send an e-mail went.
 *
 * @param problem what to tell operators, without the address of who gets the e-mail
 */
public record Delivery(Status status, @Nullable String problem) {

    public enum Status {

        SENT,

        /**
         * Something is wrong now. It is worth to try later.
         */
        FAILED,

        /**
         * The mail server does not want this e-mail, for example because the mailbox does not exist.
         */
        REFUSED
    }

    public static Delivery sent() {
        return new Delivery(Status.SENT, null);
    }

    public static Delivery failed(String problem) {
        return new Delivery(Status.FAILED, problem);
    }

    public static Delivery refused(String problem) {
        return new Delivery(Status.REFUSED, problem);
    }
}
