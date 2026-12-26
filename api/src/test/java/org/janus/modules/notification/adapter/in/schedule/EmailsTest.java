package org.janus.modules.notification.adapter.in.schedule;

import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.notification.port.in.message.INotifyUseCase;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@Tag("integration")
@DisplayName("E-mails")
class EmailsTest {

    @Inject
    INotifyUseCase notifyUser;

    @Inject
    EmailJobs jobs;

    @Inject
    MockMailbox mailbox;

    @Inject
    JdbcExecutor jdbc;

    private static Notification emailTo(String recipient) {
        return Notification.builder().userId(UUID.randomUUID()).email(recipient).subject("Hello")
                .text(List.of("Hi.")).advice(List.of()).usefulFor(Duration.ofHours(1)).build();
    }

    private static String somebody() {
        return UUID.randomUUID() + "@example.org";
    }

    @Test
    @DisplayName("go out once, after the change that they tell about, and leave nothing behind")
    void sent() {
        String recipient = somebody();

        QuarkusTransaction.requiringNew().run(() -> {
            notifyUser.execute(emailTo(recipient));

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
            notifyUser.execute(emailTo(recipient));
            throw new IllegalStateException("something else goes wrong");
        })).hasMessageContaining("something else goes wrong");
        jobs.sendEmails();

        assertThat(mailbox.getMailsSentTo(recipient)).isEmpty();
    }
}
