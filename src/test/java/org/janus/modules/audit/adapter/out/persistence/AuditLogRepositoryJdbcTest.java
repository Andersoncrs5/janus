package org.janus.modules.audit.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.audit.AuditSamples;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.port.in.chain.IChainAuditRecordsUseCase;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static java.util.Comparator.comparing;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("AuditLogRepositoryJdbc")
class AuditLogRepositoryJdbcTest extends BaseTest {

    @Inject
    AuditLogRepository repository;

    @Inject
    IChainAuditRecordsUseCase chainRecords;

    private AuditRecord only(AuditFilter filter) {
        assertThat(repository.find(filter, null, 10)).hasSize(1);
        return repository.find(filter, null, 10).getFirst();
    }

    @Test
    @DisplayName("keeps everything about a record, and the text of the data as it was")
    void insertsAndReads() {
        String door = UUID.randomUUID().toString();
        AuditRecord full = AuditSamples.record()
                .actor(new Actor(Actor.Type.USER, UUID.randomUUID(), UUID.randomUUID()))
                .subject(door)
                .client(new ClientInfo("203.0.113.9", "Firefox"))
                .traceId("0af7651916cd43dd8448eb211c80319c")
                .data("{\"z\":1,   \"a\":2}")
                .build();

        repository.insert(AuditSamples.signatures().sign(full));

        AuditRecord found = only(AuditFilter.builder().subject(door).build());
        assertThat(found.id()).isNotNull();
        assertThat(found).usingRecursiveComparison().ignoringFields("id").isEqualTo(full);
    }

    @Test
    @DisplayName("needs little: something may happen without a request and without a subject")
    void insertsMinimum() {
        String event = "door." + UUID.randomUUID();
        AuditRecord minimum = AuditSamples.record().event(event).build();

        repository.insert(AuditSamples.signatures().sign(minimum));

        assertThat(only(AuditFilter.builder().event(event).build()))
                .returns(null, AuditRecord::client)
                .returns(null, AuditRecord::subject)
                .returns(null, AuditRecord::traceId)
                .returns(new Actor(Actor.Type.SYSTEM, null, null), AuditRecord::actor);
    }

    @Test
    @DisplayName("gives the records that have a place in the order of their places")
    void findsInOrder() {
        String event = "door." + UUID.randomUUID();
        for (int i = 0; i < 3; i++) {
            repository.insert(AuditSamples.signed(event));
        }
        repository.insert(AuditSamples.signed("another event"));
        AuditFilter filter = AuditFilter.builder().event(event).build();
        assertThat(repository.findInOrder(filter, 0, 10)).as("none has a place yet").isEmpty();

        while (chainRecords.execute()) {
            // Until each one has a place
        }

        List<ChainedRecord> found = repository.findInOrder(filter, 0, 10);
        assertThat(found).hasSize(3).allMatch(ChainedRecord::hasRightHash)
                .isSortedAccordingTo(comparing(record -> record.place().position()));
        assertThat(repository.findInOrder(filter, found.getFirst().place().position(), 1))
                .isEqualTo(found.subList(1, 2));
    }

    @Test
    @DisplayName("finds what a user did together with what happened to that user")
    void involving() {
        UUID user = UUID.randomUUID();
        Actor actor = new Actor(Actor.Type.USER, user, null);
        List.of(
                AuditSamples.record().event("by the user").actor(actor),
                AuditSamples.record().event("about the user").subject(user.toString()),
                AuditSamples.record().event("both").subject(user.toString()).actor(actor),
                AuditSamples.record().event("neither").subject(UUID.randomUUID().toString())
        ).forEach(record -> repository.insert(AuditSamples.signatures().sign(record.build())));

        assertThat(repository.find(AuditFilter.builder().involving(user).build(), null, 10))
                .extracting(AuditRecord::event).containsExactly("both", "about the user", "by the user");
    }
}
