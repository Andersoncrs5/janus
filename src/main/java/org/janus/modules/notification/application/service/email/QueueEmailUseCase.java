package org.janus.modules.notification.application.service.email;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.modules.notification.port.in.email.IQueueEmailUseCase;
import org.janus.modules.notification.port.out.EmailRepository;
import org.janus.shared.infrastructure.observability.RequestTrace;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class QueueEmailUseCase implements IQueueEmailUseCase {

    private final EmailRepository repository;
    private final EmailContents contents;
    private final Clock clock;

    @Override
    public void execute(EmailMessage email, Duration usefulFor) {
        UUID id = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now(clock);
        repository.insert(new QueuedEmail(
                id, contents.seal(id, email), 0, now, now, now.plus(usefulFor), RequestTrace.current()));
    }
}
