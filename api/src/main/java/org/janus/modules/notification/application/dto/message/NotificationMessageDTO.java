package org.janus.modules.notification.application.dto.message;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.annotation.Nullable;
import org.janus.modules.notification.domain.message.Channel;
import org.janus.modules.notification.domain.message.Notification;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the system that reaches the users gets to know. docs/NOTIFICATIONS.md describes it.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NotificationMessageDTO(
        String template,
        Recipient recipient,
        boolean urgent,
        OffsetDateTime expiresAt,
        Content content,
        Map<String, Object> facts
) {

    /**
     * @param email only for who sends e-mails
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Recipient(UUID userId, @Nullable String email) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Content(String subject, List<String> text, @Nullable Link action, List<String> advice) {
    }

    public record Link(String label, String link) {
    }

    public static NotificationMessageDTO of(Notification notification, Channel channel, OffsetDateTime now) {
        Notification.Action action = notification.action();
        return new NotificationMessageDTO(
                notification.template(),
                new Recipient(notification.userId(), channel.isEmail() ? notification.email() : null),
                notification.urgent(),
                now.plus(notification.usefulFor()),
                new Content(notification.subject(), notification.text(),
                        action == null ? null : new Link(action.label(), action.link()), notification.advice()),
                notification.facts());
    }
}
