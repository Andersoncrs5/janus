package org.janus.shared.infrastructure.persistence.queue;

import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.oauth.OAuthClientSamples.webApp;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@QuarkusTest
@Tag("integration")
@DisplayName("Metrics of queues")
class QueueMetricsTest extends BaseTest {

    @Inject
    QueueMetrics metrics;

    @Inject
    MeterRegistry meters;

    @Inject
    JdbcExecutor jdbc;

    static Stream<Arguments> queues() {
        return Stream.of(
                argumentSet("e-mails", "emails", "emails",
                        "id, content, created_at, next_attempt_at, expires_at", "mark, 'sealed', since, since, until"),
                argumentSet("logouts to tell to applications", "logout-notices", "oauth_logout_notices",
                        "id, oauth_client_id, user_id, created_at, next_attempt_at, expires_at",
                        "mark, (SELECT id FROM oauth_clients LIMIT 1), mark, since, since, until"),
                argumentSet("dead-letters", "dead-letters", "dead_letters",
                        "id, queue, type, payload, reason, created_at, died_at",
                        "mark, 'doors', 'door.opened', '{}', 'no', since, since"),
                argumentSet("events", "events", "outbox",
                        "id, topic, type, subject, data, occurred_at",
                        "mark, 'janus.door', 'door.opened', 'door', '{}', since"));
    }

    @ParameterizedTest
    @MethodSource("queues")
    @DisplayName("say how much waits, and for how long, in the queue of")
    void measures(String queue, String table, String columns, String values) {
        register(webApp());
        metrics.measure();
        double before = gauge("janus.queue.size", queue);
        UUID id = UUID.randomUUID();
        jdbc.execute(new SqlStatement("INSERT INTO " + table + " (" + columns + ") SELECT " + values
                + " FROM (SELECT ?::uuid AS mark, now() - INTERVAL '3 days' AS since,"
                + " now() + INTERVAL '1 day' AS until)", List.of(id)));
        try {
            metrics.measure();

            assertThat(gauge("janus.queue.size", queue)).isEqualTo(before + 1);
            assertThat(gauge("janus.queue.age", queue)).isGreaterThanOrEqualTo(Duration.ofDays(3).toSeconds());
        } finally {
            jdbc.execute(new SqlStatement("DELETE FROM " + table + " WHERE id = ?", List.of(id)));
        }
    }

    @Test
    @DisplayName("do not count what is of no use anymore")
    void expired() {
        metrics.measure();
        double before = gauge("janus.queue.size", "emails");
        jdbc.execute(new SqlStatement("INSERT INTO emails (id, content, next_attempt_at, expires_at)"
                + " VALUES (?, 'sealed', now(), now() - INTERVAL '1 hour')", List.of(UUID.randomUUID())));

        metrics.measure();

        assertThat(gauge("janus.queue.size", "emails")).isEqualTo(before);
    }

    @Test
    @DisplayName("say how many records of the audit log wait for their place")
    void auditRecords() {
        createUserHTTP();

        metrics.measure();

        assertThat(gauge("janus.queue.size", "audit-records")).isPositive();
    }

    @Test
    @DisplayName("are taken by a job, which is measured itself like all the others")
    void measuredJob() {
        metrics.measure();

        assertThat(meters.get("scheduled.methods").tags("class", QueueMetrics.class.getName(), "exception", "none")
                .timer().count()).isPositive();
    }

    private double gauge(String name, String queue) {
        return meters.get(name).tag("queue", queue).gauge().value();
    }
}
