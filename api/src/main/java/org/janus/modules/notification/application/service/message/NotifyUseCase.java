package org.janus.modules.notification.application.service.message;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.notification.application.dto.message.NotificationMessageDTO;
import org.janus.modules.notification.application.service.email.EmailQueue;
import org.janus.modules.notification.domain.message.Channel;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.notification.port.in.message.INotifyUseCase;
import org.janus.modules.reliability.domain.outbox.OutgoingMessage;
import org.janus.modules.reliability.port.in.outbox.IQueueMessageUseCase;
import org.janus.shared.infrastructure.properties.NotifyProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Optional;

/**
 * Hands what the users have to know over to the system that reaches them, with a message in the topic of each channel.
 * The e-mails that no other system wants go from here.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class NotifyUseCase implements INotifyUseCase {

    private final NotifyProperties properties;
    private final IQueueMessageUseCase queueMessage;
    private final EmailQueue emails;
    private final Clock clock;

    @Override
    public void execute(Notification notification) {
        Arrays.stream(Channel.values())
                .filter(channel -> channel.takes(notification))
                .forEach(channel -> send(channel, notification));
    }

    private void send(Channel channel, Notification notification) {
        Optional<String> topic = properties.topicOf(channel.type());
        if (topic.isPresent()) {
            queueMessage.execute(new OutgoingMessage(channel.type(), topic.get(), notification.userId().toString(),
                    NotificationMessageDTO.of(notification, channel, OffsetDateTime.now(clock))));
        } else if (channel.isEmail()) {
            emails.add(notification);
        }
    }
}
