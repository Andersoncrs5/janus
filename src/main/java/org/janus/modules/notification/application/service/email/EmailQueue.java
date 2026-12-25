package org.janus.modules.notification.application.service.email;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.notification.port.out.EmailRepository;
import org.janus.shared.infrastructure.observability.RequestTrace;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The e-mails that Janus sends itself.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class EmailQueue {

    private final EmailRepository repository;
    private final EmailContents contents;
    private final Clock clock;

    public void add(Notification notification) {
        UUID id = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now(clock);
        repository.insert(new QueuedEmail(id, contents.seal(id, EmailMessage.of(notification)), 0, now, now,
                now.plus(notification.usefulFor()), RequestTrace.current()));
    }
}
