package org.janus.modules.audit.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.audit.AuditSamples;
import org.janus.modules.audit.domain.record.Actor;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@DisplayName("AuditLogRepositoryJdbc")
class AuditLogRepositoryJdbcTest extends BaseTest {

    @Inject
    AuditLogRepository repository;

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
}
