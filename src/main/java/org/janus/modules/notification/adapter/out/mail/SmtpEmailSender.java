package org.janus.modules.notification.adapter.out.mail;

import io.quarkus.mailer.Mail;
import io.quarkus.mailer.reactive.ReactiveMailer;
import io.smallrye.faulttolerance.api.CircuitBreakerState;
import io.smallrye.faulttolerance.api.Guard;
import io.vertx.ext.mail.SMTPException;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;
import org.janus.modules.notification.domain.email.Delivery;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.port.out.EmailSender;
import org.janus.shared.domain.validations.Texts;
import org.janus.shared.infrastructure.properties.OutboundProperties;
import org.janus.shared.infrastructure.properties.PublicAddress;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.CompletionException;

@Slf4j
@ApplicationScoped
public class SmtpEmailSender implements EmailSender {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    /**
     * How many e-mails in a row have to fail until it is the server, and not one of them.
     */
    private static final int FAILURES = 4;

    private final ReactiveMailer mailer;
    private final EmailLayout layout;
    private final PublicAddress address;
    private final Duration pause;
    private final Clock clock;
    private final Guard guard;

    private volatile Instant pausedUntil = Instant.MIN;

    /**
     * The server did not take the e-mail, but may do so later.
     */
    private static final class ServerProblem extends Exception {

        private final transient Delivery delivery;

        private ServerProblem(Delivery delivery) {
            super(delivery.problem());
            this.delivery = delivery;
        }
    }

    SmtpEmailSender(ReactiveMailer mailer, EmailLayout layout, PublicAddress address, OutboundProperties properties,
                    Clock clock) {
        this.mailer = mailer;
        this.layout = layout;
        this.address = address;
        this.pause = properties.pause();
        this.clock = clock;
        this.guard = Guard.create()
                .withDescription("mail server")
                .withCircuitBreaker()
                .requestVolumeThreshold(FAILURES)
                .failureRatio(1)
                .delay(pause.toMillis(), ChronoUnit.MILLIS)
                .onStateChange(this::hear)
                .done()
                .build();
    }

    @Override
    public boolean isPaused() {
        return clock.instant().isBefore(pausedUntil);
    }

    private void hear(CircuitBreakerState state) {
        switch (state) {
            case OPEN -> {
                pausedUntil = clock.instant().plus(pause);
                log.warn("The mail server does not work, and gets a pause of {}", pause);
            }
            case HALF_OPEN -> log.info("The pause of the mail server is over");
            case CLOSED -> log.info("The mail server works again");
        }
    }

    @Override
    public Delivery send(UUID id, EmailMessage email) {
        Mail mail = Mail.withText(email.recipient(), email.subject(), layout.text(email))
                .setHtml(layout.html(email))
                .addHeader("Message-ID", "<" + id + "@" + address.host() + ">")
                .addHeader("Auto-Submitted", "auto-generated");
        Delivery delivery = send(mail);
        if (delivery.status() != Delivery.Status.SENT) {
            log.warn("E-mail {} was not sent: {}", id, Texts.forLog(delivery.problem()));
        }
        return delivery;
    }

    private Delivery send(Mail mail) {
        try {
            return guard.call(() -> ask(mail), Delivery.class);
        } catch (ServerProblem problem) {
            return problem.delivery;
        } catch (CircuitBreakerOpenException problem) {
            return Delivery.failed("The mail server did not work the last times, and gets a pause");
        } catch (Exception problem) {
            return Delivery.failed(problem.toString());
        }
    }

    private Delivery ask(Mail mail) throws ServerProblem {
        try {
            mailer.send(mail).await().atMost(TIMEOUT);
            return Delivery.sent();
        } catch (CompletionException problem) {
            return failure(problem.getCause());
        } catch (RuntimeException problem) {
            return failure(problem);
        }
    }

    /**
     * The answers of a mail server repeat the address, so only their code goes on.
     */
    private static Delivery failure(Throwable problem) throws ServerProblem {
        if (!(problem instanceof SMTPException answer)) {
            throw new ServerProblem(Delivery.failed(problem.toString()));
        }
        int code = answer.getReplyCode();
        if (code >= 550 && code <= 554) {
            return Delivery.refused("The mail server refused it with code " + code);
        }
        throw new ServerProblem(Delivery.failed("The mail server answered with code " + code));
    }
}
