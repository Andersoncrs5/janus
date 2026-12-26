package org.janus.modules.audit.domain.chain;

import org.janus.modules.audit.AuditSamples;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.ClientInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("AuditText")
class AuditTextTest {

    private static final AuditRecord FULL = AuditRecord.builder()
            .id(7L)
            .occurredAt(OffsetDateTime.parse("2030-01-01T07:00:00.120-03:00"))
            .event("door.opened")
            .outcome(Outcome.REFUSED)
            .actor(new Actor(Actor.Type.USER,
                    UUID.fromString("00000000-0000-0000-0000-000000000001"),
                    UUID.fromString("00000000-0000-0000-0000-000000000002")))
            .subject("porta \"dos fundos\"")
            .client(new ClientInfo("203.0.113.9", "Navegação"))
            .traceId("0af7651916cd43dd8448eb211c80319c")
            .data("{\"b\": 1,\"a\":2}")
            .build();

    @Test
    @DisplayName("has every field in a fixed order, the time in UTC and the data as it was written")
    void full() {
        assertThat(AuditText.of(FULL)).isEqualTo("""
                {"occurredAt":"2030-01-01T10:00:00.120Z","event":"door.opened","outcome":"REFUSED",\
                "actorType":"USER","actorId":"00000000-0000-0000-0000-000000000001",\
                "credentialId":"00000000-0000-0000-0000-000000000002","subject":"porta \\"dos fundos\\"",\
                "ipAddress":"203.0.113.9","userAgent":"Navegação","traceId":"0af7651916cd43dd8448eb211c80319c",\
                "data":{"b": 1,"a":2}}""");
    }

    @Test
    @DisplayName("starts with the place of the record, and leaves out what has no value")
    void place() {
        AuditRecord minimum = AuditSamples.record().build();

        assertThat(AuditText.of(minimum, ChainPlace.START)).isEqualTo("""
                {"position":1,"occurredAt":"2030-01-01T10:00:00.123456Z","event":"door.opened","outcome":"SUCCESS",\
                "actorType":"SYSTEM","data":{}}""");
        assertThat(AuditText.of(minimum, new ChainPlace(41, "the-hash"))).startsWith("""
                {"position":42,"previousHash":"the-hash","occurredAt":""");
    }

    @Test
    @DisplayName("says in whose place an operator did it, right after who the operator is")
    void operator() {
        UUID operator = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID session = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID user = UUID.fromString("00000000-0000-0000-0000-000000000003");

        assertThat(AuditText.of(AuditSamples.record()
                .actor(new Actor(Actor.Type.OPERATOR, operator, session, user)).build())).endsWith("""
                "actorType":"OPERATOR","actorId":"00000000-0000-0000-0000-000000000001",\
                "credentialId":"00000000-0000-0000-0000-000000000002",\
                "actingAs":"00000000-0000-0000-0000-000000000003","data":{}}""");
    }
}
