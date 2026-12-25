package org.janus.modules.reliability.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.annotation.Nullable;
import jakarta.inject.Inject;
import org.janus.modules.reliability.application.dto.inbox.InboxFilterDTO;
import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.modules.reliability.domain.inbox.InboxStatus;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.reliability.CommandSamples.TRACEPARENT;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("InboxRepositoryJdbc")
class InboxRepositoryJdbcTest {

    private static final OffsetDateTime NOW = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);

    @Inject
    InboxRepository repository;

    private static InboxMessage message(@Nullable UUID sender, String messageId, String type, InboxStatus status) {
        return InboxMessage.builder().id(UUID.randomUUID()).senderId(sender).messageId(messageId)
                .source("https://shop.example.org").type(type).status(status)
                .code(status == InboxStatus.REFUSED ? "conflict" : null)
                .reason(status == InboxStatus.REFUSED ? "It is open" : null)
                .receivedAt(NOW).traceparent(TRACEPARENT)
                .build();
    }

    private static InboxMessage waiting(UUID sender, String messageId, String keyHash, OffsetDateTime at, int waits) {
        return message(sender, messageId, "door.open", InboxStatus.WAITING).toBuilder()
                .receivedAt(at).waits(waits).nextAttemptAt(at.plusSeconds(10)).keyHash(keyHash).contentHash("content")
                .build();
    }

    @Test
    @DisplayName("takes a message of an application once, whatever the others call theirs")
    void once() {
        UUID shop = UUID.randomUUID();
        InboxMessage message = message(shop, "order-1", "door.open", InboxStatus.COMPLETED);

        assertThat(repository.insert(message)).isTrue();
        assertThat(repository.findById(message.id())).contains(message);

        assertThat(repository.insert(message(shop, "order-1", "door.open", InboxStatus.COMPLETED))).isFalse();
        assertThat(repository.insert(message(UUID.randomUUID(), "order-1", "door.open", InboxStatus.COMPLETED)))
                .as("another application").isTrue();
        assertThat(repository.insert(message(null, "order-1", "door.open", InboxStatus.REFUSED)))
                .as("somebody unknown cannot take the place of an application").isTrue();
    }

    @Test
    @DisplayName("notes what a message was good for in the end")
    void completes() {
        InboxMessage refused = message(UUID.randomUUID(), "order-1", "door.open", InboxStatus.REFUSED);
        repository.insert(refused);
        UUID door = UUID.randomUUID();

        repository.complete(refused.id(), door);

        assertThat(repository.findById(refused.id())).get()
                .returns(InboxStatus.COMPLETED, InboxMessage::status)
                .returns(door, InboxMessage::resultId)
                .returns(null, InboxMessage::code)
                .returns(null, InboxMessage::reason);
    }

    @Test
    @DisplayName("finds the messages of an application, by how they went, the last ones first")
    void filters() {
        UUID shop = UUID.randomUUID();
        InboxMessage first = message(shop, "order-1", "door.open", InboxStatus.COMPLETED);
        InboxMessage last = message(shop, "order-2", "door.close", InboxStatus.REFUSED).toBuilder()
                .receivedAt(NOW.plusSeconds(1)).waits(2).build();
        List.of(first, last, message(UUID.randomUUID(), "order-1", "door.open", InboxStatus.COMPLETED))
                .forEach(repository::insert);
        InboxFilterDTO filter = new InboxFilterDTO();
        filter.setSenderId(shop);
        assertThat(repository.findAll(filter).getContent()).containsExactly(last, first);

        filter.setStatus(InboxStatus.REFUSED);
        assertThat(repository.findAll(filter).getContent()).containsExactly(last);
        filter.setType("door.open");
        assertThat(repository.findAll(filter).getContent()).isEmpty();
        filter.setStatus(null);
        filter.setMessageId("order-1");
        assertThat(repository.findAll(filter).getContent()).containsExactly(first);

        filter = new InboxFilterDTO();
        filter.setSenderId(shop);
        filter.setWaitsMin(1);
        assertThat(repository.findAll(filter).getContent()).containsExactly(last);
        filter.setNextAttemptAtMin(NOW);
        assertThat(repository.findAll(filter).getContent()).as("it does not wait anymore").isEmpty();
    }

    @Test
    @DisplayName("finds a message only while it waits")
    void waits() {
        UUID shop = UUID.randomUUID();
        InboxMessage waiting = waiting(shop, "order-1", "ana", NOW, 1);
        repository.insert(waiting);

        assertThat(repository.findWaiting(shop, "order-1")).contains(waiting);
        assertThat(repository.findWaitingForUpdate(shop, "order-1")).contains(waiting);
        assertThat(repository.findWaiting(UUID.randomUUID(), "order-1")).as("another application").isEmpty();

        InboxMessage refused = waiting.toBuilder().status(InboxStatus.REFUSED).code("conflict").reason("It is open")
                .waits(2).nextAttemptAt(null).keyHash(null).contentHash(null).build();
        repository.update(refused);

        assertThat(repository.findById(waiting.id())).contains(refused);
        assertThat(repository.findWaiting(shop, "order-1")).isEmpty();
        assertThat(repository.findWaitingForUpdate(shop, "order-1")).isEmpty();
    }

    @Test
    @DisplayName("knows how far the ones in front with the same key are, whoever sent them")
    void inFront() {
        String ana = UUID.randomUUID().toString();
        repository.insert(waiting(UUID.randomUUID(), "order-1", ana, NOW, 1));
        repository.insert(waiting(UUID.randomUUID(), "order-1", ana, NOW.plusSeconds(1), 3));
        repository.insert(waiting(UUID.randomUUID(), "order-1", "somebody else", NOW, 9));

        assertThat(repository.mostWaitsInFront(ana, NOW)).as("the first one").isZero();
        assertThat(repository.mostWaitsInFront(ana, NOW.plusSeconds(1))).as("the second one").isEqualTo(1);
        assertThat(repository.mostWaitsInFront(ana, NOW.plusSeconds(2))).as("a new one").isEqualTo(3);
    }
}
