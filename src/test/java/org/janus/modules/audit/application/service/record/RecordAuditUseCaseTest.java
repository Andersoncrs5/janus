package org.janus.modules.audit.application.service.record;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.janus.modules.audit.AuditSamples;
import org.janus.modules.audit.application.service.chain.RecordSignatures;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.Refusal;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.type;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RecordAuditUseCase")
class RecordAuditUseCaseTest {

    private record DoorOpened(UUID doorId, int times) implements DomainEvent {
        @Override
        public String type() {
            return "door.opened";
        }

        @Override
        public String subject() {
            return doorId.toString();
        }
    }

    private record DoorStayedClosed(String reason) implements Refusal {

        @Override
        public String type() {
            return "door.stayed-closed";
        }

        @Override
        public String subject() {
            return null;
        }
    }

    private static final DoorOpened EVENT = new DoorOpened(UUID.randomUUID(), 3);
    private static final ClientInfo CLIENT = new ClientInfo("203.0.113.9", "Firefox");

    @Mock
    AuditLogRepository repository;

    @Spy
    JsonCodec json = new JsonCodec(new ObjectMapper());

    @Spy
    RecordSignatures signatures = AuditSamples.signatures();

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    RecordAuditUseCase useCase;

    @Captor
    ArgumentCaptor<SignedRecord> stored;

    @Test
    @DisplayName("keeps what happened, when, who did it and from where")
    void keeps() {
        Caller caller = Caller.builder()
                .type(Caller.Type.SESSION).userId(UUID.randomUUID()).credentialId(UUID.randomUUID()).build();

        useCase.execute(EVENT, new Provenance(caller, CLIENT, "0af7651916cd43dd8448eb211c80319c"));

        verify(repository).insert(stored.capture());
        assertThat(signatures.isRight(stored.getValue())).isTrue();
        assertThat(stored.getValue().record()).isEqualTo(AuditRecord.builder()
                .occurredAt(clock.now())
                .event("door.opened")
                .outcome(Outcome.SUCCESS)
                .actor(new Actor(Actor.Type.USER, caller.userId(), caller.credentialId()))
                .subject(EVENT.doorId().toString())
                .client(CLIENT)
                .traceId("0af7651916cd43dd8448eb211c80319c")
                .data("{\"doorId\":\"" + EVENT.doorId() + "\",\"times\":3}")
                .build());
    }

    @Test
    @DisplayName("keeps what somebody did not get, and why")
    void refusal() {
        useCase.execute(new DoorStayedClosed("wrong_key"), new Provenance(null, CLIENT, null));

        verify(repository).insert(stored.capture());
        assertThat(signatures.isRight(stored.getValue())).isTrue();
        assertThat(stored.getValue().record()).isEqualTo(AuditRecord.builder()
                .occurredAt(clock.now())
                .event("door.stayed-closed")
                .outcome(Outcome.REFUSED)
                .actor(new Actor(Actor.Type.ANONYMOUS, null, null))
                .client(CLIENT)
                .data("{\"reason\":\"wrong_key\"}")
                .build());
    }

    @Test
    @DisplayName("keeps the time as precisely as the database, or else the signature would be wrong later")
    void precision() {
        clock.advance(Duration.ofNanos(123_456_789));

        useCase.execute(EVENT, new Provenance(null, null, null));

        verify(repository).insert(stored.capture());
        assertThat(stored.getValue().record().occurredAt().getNano()).isEqualTo(123_456_000);
    }
}
