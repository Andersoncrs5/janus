package org.janus.modules.reliability.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.reliability.application.dto.outbox.OutboxFilterDTO;
import org.janus.modules.reliability.domain.outbox.OutboxEntry;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.OutboxStatus;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.filter.TextMatch;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("OutboxRepositoryJdbc")
class OutboxRepositoryJdbcTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T10:00:00Z");
    private static final String TRACEPARENT = "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01";

    @Inject
    OutboxRepository repository;

    @Inject
    JdbcExecutor jdbc;

    private OutboxEvent insert(String traceparent) {
        return insert("janus.door", traceparent);
    }

    private OutboxEvent insert(String topic, String traceparent) {
        OutboxEvent event = new OutboxEvent(UUID.randomUUID(), topic, "door.opened", UUID.randomUUID().toString(),
                "{\"times\": 3}", OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS), traceparent);
        repository.insert(event);
        return event;
    }

    @Test
    @TestTransaction
    @DisplayName("finds the events in the order that they were written, some at a time")
    void findsOldest() {
        jdbc.execute(new SqlStatement("DELETE FROM outbox", List.of()));
        OutboxEvent first = insert(TRACEPARENT);
        OutboxEvent second = insert(null);
        insert(null);

        assertThat(repository.findOldest(2, Set.of())).containsExactly(first, second);
    }

    @Test
    @TestTransaction
    @DisplayName("leaves out the events of the topics that have a problem")
    void otherTopics() {
        jdbc.execute(new SqlStatement("DELETE FROM outbox", List.of()));
        insert("janus.window", null);
        OutboxEvent door = insert("janus.door", null);
        insert("janus.roof", null);

        assertThat(repository.findOldest(10, Set.of("janus.window", "janus.roof"))).containsExactly(door);
    }

    @Test
    @TestTransaction
    @DisplayName("remembers the events that were published, and only waits with the others, even an older one")
    void settles() {
        jdbc.execute(new SqlStatement("DELETE FROM outbox", List.of()));
        OutboxEvent older = insert(null);
        OutboxEvent published = insert(TRACEPARENT);
        OutboxEvent newer = insert(null);

        repository.settle(List.of(published.id()), OutboxStatus.SENT, NOW);

        assertThat(repository.findOldest(10, Set.of())).containsExactly(older, newer);
        assertThat(repository.count()).isEqualTo(2);
        assertThat(repository.findById(published.id())).contains(new OutboxEntry(published, OutboxStatus.SENT, NOW));
        assertThat(repository.findById(older.id())).contains(new OutboxEntry(older, OutboxStatus.WAITING, null));
    }

    @ParameterizedTest
    @TestTransaction
    @EnumSource(value = OutboxStatus.class, names = {"SENT", "REFUSED"})
    @DisplayName("forgets the secrets of a message as soon as nobody needs them here")
    void forgetsSecrets(OutboxStatus status) {
        OutboxEvent sealed = insert(null).toBuilder().id(UUID.randomUUID()).data("\"c2VjcmV0\"").build();
        repository.insert(sealed);

        repository.settle(List.of(sealed.id()), status, NOW);

        assertThat(repository.findById(sealed.id())).get().extracting(entry -> entry.event().data()).isNull();
    }

    @Test
    @TestTransaction
    @DisplayName("lets an event that was refused wait again, behind the others")
    void again() {
        jdbc.execute(new SqlStatement("DELETE FROM outbox", List.of()));
        OutboxEvent refused = insert(null);
        OutboxEvent other = insert(null);
        repository.settle(List.of(refused.id()), OutboxStatus.REFUSED, NOW);
        OutboxEvent again = refused.toBuilder().topic("janus.window").build();

        repository.insertAgain(again);

        assertThat(repository.findOldest(10, Set.of())).containsExactly(other, again);
        assertThat(repository.findById(again.id())).contains(new OutboxEntry(again, OutboxStatus.WAITING, null));
    }

    @Test
    @TestTransaction
    @DisplayName("lists the events by what they are about, how they ended and when")
    void lists() {
        jdbc.execute(new SqlStatement("DELETE FROM outbox", List.of()));
        OutboxEvent door = insert("janus.door", null);
        OutboxEvent window = insert("janus.window", null);
        repository.settle(List.of(door.id()), OutboxStatus.SENT, NOW);

        assertThat(idsOf(new OutboxFilterDTO())).containsExactlyInAnyOrder(door.id(), window.id());
        assertThat(idsOf(OutboxFilterDTO.builder().topic("janus.window").build())).containsExactly(window.id());
        assertThat(idsOf(OutboxFilterDTO.builder().subject(door.subject()).build())).containsExactly(door.id());
        assertThat(idsOf(OutboxFilterDTO.builder().type("door").typeMatch(TextMatch.STARTS_WITH).build())).hasSize(2);
        assertThat(idsOf(OutboxFilterDTO.builder().status(OutboxStatus.WAITING).build())).containsExactly(window.id());
        assertThat(idsOf(OutboxFilterDTO.builder().settledAtMin(NOW).settledAtMax(NOW.plusSeconds(1)).build()))
                .containsExactly(door.id());
        assertThat(idsOf(OutboxFilterDTO.builder().occurredAtMin(OffsetDateTime.now().plusHours(1)).build()))
                .isEmpty();
    }

    private List<UUID> idsOf(OutboxFilterDTO filter) {
        return repository.findAll(filter).getContent().stream().map(entry -> entry.event().id()).toList();
    }
}
