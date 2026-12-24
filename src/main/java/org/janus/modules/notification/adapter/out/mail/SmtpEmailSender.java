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
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.net.URI;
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
    private final TokenProperties tokens;

    @Override
    public Delivery send(UUID id, EmailMessage email) {
        Mail mail = Mail.withText(email.recipient(), email.subject(), layout.text(email))
                .setHtml(layout.html(email))
                .addHeader("Message-ID", "<" + id + "@" + URI.create(tokens.issuer()).getHost() + ">")
                .addHeader("Auto-Submitted", "auto-generated");
        try {
            mailer.send(mail).await().atMost(TIMEOUT);
            return Delivery.SENT;
        } catch (CompletionException problem) {
            return failure(id, problem.getCause());
        } catch (RuntimeException problem) {
            return failure(id, problem);
        }
    }

    /**
     * The answers of a mail server repeat the address, so only their code goes to the log.
     */
    private static Delivery failure(UUID id, Throwable problem) {
        if (!(problem instanceof SMTPException answer)) {
            log.warn("E-mail {} was not sent, and goes again later: {}", id, problem.toString());
            return Delivery.FAILED;
        }
        if (answer.getReplyCode() >= 550 && answer.getReplyCode() <= 554) {
            log.warn("E-mail {} was refused by the mail server with code {}", id, answer.getReplyCode());
            return Delivery.REFUSED;
        }
        log.warn("The mail server answered {}, so e-mail {} goes again later", answer.getReplyCode(), id);
        return Delivery.FAILED;
    }
}
