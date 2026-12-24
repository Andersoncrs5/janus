package org.janus.modules.reliability.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@DisplayName("OutboxRepositoryJdbc")
class OutboxRepositoryJdbcTest {

    @Inject
    OutboxRepository repository;

    @Inject
    JdbcExecutor jdbc;

    private OutboxEvent insert(String traceparent) {
        OutboxEvent event = new OutboxEvent(UUID.randomUUID(), "door.opened", UUID.randomUUID().toString(),
                "{\"times\": 3}", OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS), traceparent);
        repository.insert(event);
        return event;
    }

    @Test
    @TestTransaction
    @DisplayName("finds the events in the order that they were written, some at a time")
    void findsOldest() {
        jdbc.execute(new SqlStatement("DELETE FROM outbox", List.of()));
        OutboxEvent first = insert("00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01");
        OutboxEvent second = insert(null);
        insert(null);

        assertThat(repository.findOldest(2)).containsExactly(first, second);
    }

    @Test
    @TestTransaction
    @DisplayName("deletes the events that were published and no other, even an older one")
    void deletes() {
        jdbc.execute(new SqlStatement("DELETE FROM outbox", List.of()));
        OutboxEvent older = insert(null);
        OutboxEvent published = insert(null);
        OutboxEvent newer = insert(null);

        repository.delete(List.of(published.id()));

        assertThat(repository.findOldest(10)).containsExactly(older, newer);
    }
}
