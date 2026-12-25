package org.janus.modules.notification.application.service.email;

import io.opentelemetry.context.Scope;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.notification.domain.email.Delivery;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.modules.notification.port.in.email.ISendEmailsUseCase;
import org.janus.modules.notification.port.out.EmailRepository;
import org.janus.modules.notification.port.out.EmailSender;
import org.janus.shared.domain.deadletter.DeadLetters;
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
@ApplicationScoped
@RequiredArgsConstructor
public class SendEmailsUseCase implements ISendEmailsUseCase {

    /**
     * Longer than any attempt takes. After it another instance tries, because the one that took the e-mail is gone.
     */
    private static final Duration CLAIM = Duration.ofMinutes(2);

    private static final DoublingDelay WAIT = new DoublingDelay(Duration.ofSeconds(30), Duration.ofHours(1));


    private final EmailRepository repository;
    private final EmailContents contents;
    private final EmailSender sender;
    private final EmailLetters letters;
    private final DeadLetters deadLetters;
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
            switch (delivery.status()) {
                case SENT -> forget(email, Outcome.DELIVERED);
                case REFUSED -> giveUp(email, delivery.problem(), Outcome.REFUSED);
                case FAILED -> tryLater(email, delivery.problem());
            }
            return delivery.status() != Delivery.Status.FAILED;
        }
    }

    private void tryLater(QueuedEmail email, String problem) {
        OffsetDateTime next = OffsetDateTime.now(clock).plus(WAIT.spreadAfter(email.attempts()));
        if (next.isBefore(email.expiresAt())) {
            repository.postpone(email.id(), next);
            deliveries.count(EmailLetters.QUEUE, Outcome.POSTPONED);
            return;
        }
        giveUp(email, "Attempt " + email.attempts() + " was the last one. " + problem, Outcome.GIVEN_UP);
    }

    private void giveUp(QueuedEmail email, String reason, Outcome outcome) {
        deadLetters.keep(letters.of(email, reason));
        forget(email, outcome);
    }

    private void forget(QueuedEmail email, Outcome outcome) {
        repository.delete(email.id());
        deliveries.count(EmailLetters.QUEUE, outcome);
    }
}
