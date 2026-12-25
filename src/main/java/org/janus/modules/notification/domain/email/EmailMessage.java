package org.janus.modules.notification.domain.email;

import jakarta.annotation.Nullable;
import org.janus.modules.notification.domain.message.Notification;

import java.util.List;

/**
 * What an e-mail says. All of them look the same, so nobody writes HTML to send one.
 *
 * @param intro  why the reader gets it
 * @param action what the reader can do now
 * @param outro  what else they should know
 */
public record EmailMessage(String recipient, String subject, List<String> intro, @Nullable Action action, List<String> outro) {

    public record Action(String label, String link) {
    }

    public static EmailMessage of(Notification notification) {
        Notification.Action action = notification.action();
        return new EmailMessage(notification.email(), notification.subject(), notification.text(),
                action == null ? null : new Action(action.label(), action.link()), notification.advice());
    }

    /**
     * Leaves out the rest, which has links that must not end in a log.
     */
    @Override
    public String toString() {
        return "EmailMessage[" + subject + "]";
    }
}
