package org.janus.modules.notification.application.service.email;

import io.opentelemetry.context.Scope;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.notification.domain.email.Delivery;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.modules.notification.port.in.email.ISendEmailsUseCase;
import org.janus.modules.notification.port.out.EmailRepository;
import org.janus.modules.notification.port.out.EmailSender;
import org.janus.shared.domain.retry.DoublingDelay;
import org.janus.shared.infrastructure.observability.DeliveryMetrics;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.janus.shared.infrastructure.observability.RequestTrace;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Not a transaction, so that nothing in the database waits for a mail server. An e-mail may go twice, if the instance
 * that sent it stops before it says so.
 */
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class SendEmailsUseCase implements ISendEmailsUseCase {

    /**
     * Longer than any attempt takes. After it another instance tries, because the one that took the e-mail is gone.
     */
    private static final Duration CLAIM = Duration.ofMinutes(2);

    private static final DoublingDelay WAIT = new DoublingDelay(Duration.ofSeconds(30), Duration.ofHours(1));

    private static final String QUEUE = "emails";

    private final EmailRepository repository;
    private final EmailContents contents;
    private final EmailSender sender;
    private final DeliveryMetrics deliveries;
    private final Clock clock;

    @Override
    public void execute() {
        Optional<QueuedEmail> email;
        do {
            OffsetDateTime now = OffsetDateTime.now(clock);
            email = repository.claim(now, now.plus(CLAIM));
        } while (email.isPresent() && deliver(email.get()));
    }

    /**
     * @return whether it is worth to go on with the others
     */
    private boolean deliver(QueuedEmail email) {
        try (Scope _ = RequestTrace.resume(email.traceparent())) {
            Delivery delivery = sender.send(email.id(), contents.open(email));
            if (delivery == Delivery.FAILED) {
                tryLater(email);
                return false;
            }
            repository.delete(email.id());
            deliveries.count(QUEUE, delivery == Delivery.SENT ? Outcome.DELIVERED : Outcome.REFUSED);
            return true;
        }
    }

    private void tryLater(QueuedEmail email) {
        OffsetDateTime next = OffsetDateTime.now(clock).plus(WAIT.after(email.attempts()));
        if (next.isBefore(email.expiresAt())) {
            repository.postpone(email.id(), next);
            deliveries.count(QUEUE, Outcome.POSTPONED);
            return;
        }
        repository.delete(email.id());
        deliveries.count(QUEUE, Outcome.GIVEN_UP);
        log.error("E-mail {} was not sent in {} attempts, and is of no use anymore", email.id(), email.attempts());
    }
}
