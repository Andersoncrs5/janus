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
        return new InboxMessage(UUID.randomUUID(), sender, messageId, "https://shop.example.org", type, status, null,
                status == InboxStatus.REFUSED ? "conflict" : null, status == InboxStatus.REFUSED ? "It is open" : null,
                NOW, TRACEPARENT);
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
        InboxMessage last = new InboxMessage(UUID.randomUUID(), shop, "order-2", "https://shop.example.org",
                "door.close", InboxStatus.REFUSED, null, "conflict", "It is closed", NOW.plusSeconds(1), null);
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
    }
}
