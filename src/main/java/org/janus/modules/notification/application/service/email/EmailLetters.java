package org.janus.modules.notification.application.service.email;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.modules.notification.port.out.EmailRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetterQueue;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.JsonCodec;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * The e-mails that nobody got. They stay encrypted, and only say what they were about.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class EmailLetters implements DeadLetterQueue {

    static final String QUEUE = "emails";

    private static final Duration ANOTHER_CHANCE = Duration.ofDays(1);

    private final EmailRepository repository;
    private final EmailContents contents;
    private final JsonCodec json;
    private final Clock clock;

    private record Payload(String content, OffsetDateTime expiresAt) {
    }

    DeadLetter of(QueuedEmail email, String reason) {
        return new DeadLetter(email.id(), QUEUE, contents.open(email).subject(), null,
                json.write(new Payload(email.content(), email.expiresAt())), reason,
                email.createdAt(), OffsetDateTime.now(clock), email.traceparent());
    }

    @Override
    public String name() {
        return QUEUE;
    }

    @Override
    public boolean hasSecrets() {
        return true;
    }

    @Override
    public Result<Void> resend(DeadLetter letter, Caller operator) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        Payload payload = json.read(letter.payload(), Payload.class);
        QueuedEmail email = new QueuedEmail(letter.id(), payload.content(), 0, letter.createdAt(), now,
                payload.expiresAt(), letter.traceparent());
        if (!email.expiresAt().isAfter(now)) {
            if (contents.open(email).action() != null) {
                return Result.conflict("The link in this e-mail does not work anymore");
            }
            email = email.toBuilder().expiresAt(now.plus(ANOTHER_CHANCE)).build();
        }
        repository.insert(email);
        return Result.ok();
    }
}
