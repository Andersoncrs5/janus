package org.janus.modules.notification.adapter.out.persistence;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.modules.notification.port.out.EmailRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("EmailRepositoryJdbc")
class EmailRepositoryJdbcTest {

    private static final OffsetDateTime NOW = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
    private static final OffsetDateTime CLAIMED_UNTIL = NOW.plusMinutes(2);

    @Inject
    EmailRepository repository;

    @Inject
    JdbcExecutor jdbc;

    @BeforeEach
    @AfterEach
    void emptyQueue() {
        QuarkusTransaction.requiringNew()
                .run(() -> jdbc.execute(new SqlStatement("DELETE FROM emails", List.of())));
    }

    private QueuedEmail queued(OffsetDateTime nextAttemptAt, OffsetDateTime expiresAt) {
        QueuedEmail email = new QueuedEmail(UUID.randomUUID(), "sealed", 0, NOW, nextAttemptAt, expiresAt,
                "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01");
        repository.insert(email);
        return email;
    }

    @Test
    @DisplayName("gives the e-mail that waits for longer, once, until the time of who took it is over")
    void claims() {
        QueuedEmail second = queued(NOW.minusSeconds(1), NOW.plusHours(1));
        QueuedEmail first = queued(NOW.minusSeconds(2), NOW.plusHours(1));

        assertThat(repository.claim(NOW, CLAIMED_UNTIL))
                .contains(first.toBuilder().attempts(1).nextAttemptAt(CLAIMED_UNTIL).build());
        assertThat(repository.claim(NOW, CLAIMED_UNTIL)).map(QueuedEmail::id).contains(second.id());
        assertThat(repository.claim(NOW, CLAIMED_UNTIL)).isEmpty();

        assertThat(repository.claim(CLAIMED_UNTIL, CLAIMED_UNTIL.plusMinutes(2))).get()
                .returns(2, QueuedEmail::attempts);
    }

    @Test
    @DisplayName("leaves out the e-mails whose time did not come, and the ones that are of no use anymore")
    void notDue() {
        queued(NOW.plusSeconds(1), NOW.plusHours(1));
        queued(NOW.minusHours(2), NOW);

        assertThat(repository.claim(NOW, CLAIMED_UNTIL)).isEmpty();
    }

    @Test
    @DisplayName("postpones an e-mail, and forgets another one")
    void postponesAndDeletes() {
        QueuedEmail postponed = queued(NOW, NOW.plusHours(1));
        QueuedEmail deleted = queued(NOW, NOW.plusHours(1));

        repository.postpone(postponed.id(), NOW.plusMinutes(5));
        repository.delete(deleted.id());

        assertThat(repository.claim(NOW.plusMinutes(4), CLAIMED_UNTIL)).isEmpty();
        assertThat(repository.claim(NOW.plusMinutes(5), CLAIMED_UNTIL)).map(QueuedEmail::id).contains(postponed.id());
    }

    @Test
    @DisplayName("does not wait for an e-mail that another instance is taking at the same moment")
    void skipsLocked() {
        UUID taken = QuarkusTransaction.requiringNew().call(() -> queued(NOW.minusHours(1), NOW.plusHours(1)).id());

        assertThat(repository.claim(NOW, CLAIMED_UNTIL)).map(QueuedEmail::id).contains(taken);

        assertThat(QuarkusTransaction.requiringNew().call(() -> repository.claim(NOW, CLAIMED_UNTIL))).isEmpty();
    }
}
