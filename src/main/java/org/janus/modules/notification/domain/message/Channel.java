package org.janus.modules.notification.domain.message;

import lombok.RequiredArgsConstructor;

import java.util.Locale;
import java.util.function.Predicate;

/**
 * A way to reach a user. Each one has a topic of its own, because another provider takes care of it.
 */
@RequiredArgsConstructor
public enum Channel {

    EMAIL(notification -> notification.email() != null && !notification.hasSecret()),

    /**
     * The e-mails whose link lets in whoever has it. Alone in a topic, few may read them, and Kafka can forget them soon.
     */
    EMAIL_LINK(notification -> notification.email() != null && notification.hasSecret()),

    /**
     * Costs money and wakes people up.
     */
    SMS(notification -> notification.urgent() && !notification.hasSecret()),

    PUSH(notification -> !notification.hasSecret()),

    /**
     * What the applications show inside of them, such as under a bell.
     */
    IN_APP(notification -> !notification.hasSecret());

    private final Predicate<Notification> taken;

    public boolean takes(Notification notification) {
        return taken.test(notification);
    }

    public boolean isEmail() {
        return this == EMAIL || this == EMAIL_LINK;
    }

    /**
     * @return the kind of its messages, such as {@code notification.in-app}
     */
    public String type() {
        return "notification." + name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
