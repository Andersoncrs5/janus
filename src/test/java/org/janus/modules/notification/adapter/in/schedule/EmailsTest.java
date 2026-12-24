package org.janus.modules.notification.adapter.in.schedule;

import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.port.in.email.IQueueEmailUseCase;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@DisplayName("E-mails")
class EmailsTest {

    @Inject
    IQueueEmailUseCase queueEmail;

    @Inject
    EmailJobs jobs;

    @Inject
    MockMailbox mailbox;

    @Inject
    JdbcExecutor jdbc;

    private static EmailMessage emailTo(String recipient) {
        return new EmailMessage(recipient, "Hello", List.of("Hi."), null, List.of());
    }

    private static String somebody() {
        return UUID.randomUUID() + "@example.org";
    }

    @Test
    @DisplayName("go out once, after the change that they tell about, and leave nothing behind")
    void sent() {
        String recipient = somebody();

        QuarkusTransaction.requiringNew().run(() -> {
            queueEmail.execute(emailTo(recipient), Duration.ofHours(1));

            QuarkusTransaction.suspendingExisting().run(jobs::sendEmails);
            assertThat(mailbox.getMailsSentTo(recipient)).isEmpty();
        });
        jobs.sendEmails();
        jobs.sendEmails();

        assertThat(mailbox.getMailsSentTo(recipient)).singleElement()
                .returns("Hello", Mail::getSubject)
                .satisfies(mail -> assertThat(mail.getText()).startsWith("Hi."));
        assertThat(jdbc.count(new SqlStatement("SELECT count(*) FROM emails", List.of()))).isZero();
    }

    @Test
    @DisplayName("do not go out when the change does not happen")
    void notSent() {
        String recipient = somebody();

        assertThatThrownBy(() -> QuarkusTransaction.requiringNew().run(() -> {
            queueEmail.execute(emailTo(recipient), Duration.ofHours(1));
            throw new IllegalStateException("something else goes wrong");
        })).hasMessageContaining("something else goes wrong");
        jobs.sendEmails();

        assertThat(mailbox.getMailsSentTo(recipient)).isEmpty();
    }
}
