package org.janus.modules.notification.adapter.out.mail;

import io.quarkus.mailer.Mail;
import io.quarkus.mailer.reactive.ReactiveMailer;
import io.vertx.ext.mail.SMTPException;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.notification.domain.email.Delivery;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.port.out.EmailSender;
import org.janus.shared.infrastructure.properties.PublicAddress;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletionException;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class SmtpEmailSender implements EmailSender {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final ReactiveMailer mailer;
    private final EmailLayout layout;
    private final PublicAddress address;

    @Override
    public Delivery send(UUID id, EmailMessage email) {
        Mail mail = Mail.withText(email.recipient(), email.subject(), layout.text(email))
                .setHtml(layout.html(email))
                .addHeader("Message-ID", "<" + id + "@" + address.host() + ">")
                .addHeader("Auto-Submitted", "auto-generated");
        try {
            mailer.send(mail).await().atMost(TIMEOUT);
            return Delivery.sent();
        } catch (CompletionException problem) {
            return failure(id, problem.getCause());
        } catch (RuntimeException problem) {
            return failure(id, problem);
        }
    }

    /**
     * The answers of a mail server repeat the address, so only their code goes on.
     */
    private static Delivery failure(UUID id, Throwable problem) {
        Delivery delivery = problem instanceof SMTPException answer
                ? refusal(answer.getReplyCode())
                : Delivery.failed(problem.toString());
        log.warn("E-mail {} was not sent: {}", id, delivery.problem());
        return delivery;
    }

    private static Delivery refusal(int code) {
        return code >= 550 && code <= 554
                ? Delivery.refused("The mail server refused it with code " + code)
                : Delivery.failed("The mail server answered with code " + code);
    }
}
