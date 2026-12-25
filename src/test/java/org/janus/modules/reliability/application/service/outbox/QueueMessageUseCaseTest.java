package org.janus.modules.reliability.application.service.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.opentelemetry.context.Scope;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.OutgoingMessage;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.security.SecretCipherPort;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.janus.shared.infrastructure.security.AesGcmSecretCipherAdapter;
import org.janus.support.TestClock;
import org.janus.support.TestKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("QueueMessageUseCase")
class QueueMessageUseCaseTest {

    private static final String TRACEPARENT = "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01";
    private static final OutgoingMessage MESSAGE = new OutgoingMessage(
            "notification.email", "janus.email.notify", "ana", Map.of("link", "https://id.janus.org/reset?token=abc"));

    @Mock
    OutboxRepository repository;

    @Captor
    ArgumentCaptor<OutboxEvent> stored;

    private final TestClock clock = new TestClock();
    private final SecretCipherPort cipher = new AesGcmSecretCipherAdapter(TestKeys.of('a'));
    private SealedMessages sealed;
    private QueueMessageUseCase useCase;

    @BeforeEach
    void create() {
        sealed = new SealedMessages(cipher, new JsonCodec(new ObjectMapper()));
        useCase = new QueueMessageUseCase(repository, sealed, clock);
    }

    @Test
    @DisplayName("leaves the message in the outbox, for its topic, with the request that it comes from")
    void queues() {
        try (Scope _ = RequestTrace.resume(TRACEPARENT)) {
            useCase.execute(MESSAGE);
        }

        verify(repository).insert(stored.capture());
        assertThat(stored.getValue())
                .returns("janus.email.notify", OutboxEvent::topic)
                .returns("notification.email", OutboxEvent::type)
                .returns("ana", OutboxEvent::subject)
                .returns(clock.now(), OutboxEvent::occurredAt)
                .returns(TRACEPARENT, OutboxEvent::traceparent);
    }

    @Test
    @DisplayName("keeps what it says from who reads the table, and not from who gets it")
    void encrypts() {
        useCase.execute(MESSAGE);

        verify(repository).insert(stored.capture());
        assertThat(stored.getValue().data()).startsWith("\"v1.").doesNotContain("reset", "abc");
        assertThat(sealed.open(stored.getValue()))
                .isEqualTo(stored.getValue().toBuilder()
                        .data("{\"link\":\"https://id.janus.org/reset?token=abc\"}").build());
    }

    @Test
    @DisplayName("ties what it says to the message, so that nobody moves it to another one")
    void bound() {
        useCase.execute(MESSAGE);
        useCase.execute(MESSAGE);

        verify(repository, times(2)).insert(stored.capture());
        OutboxEvent moved = stored.getAllValues().getFirst().toBuilder()
                .data(stored.getAllValues().getLast().data()).build();
        assertThatThrownBy(() -> sealed.open(moved)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("does not touch the events that say what everybody may know")
    void events() {
        OutboxEvent event = new OutboxEvent(UUID.randomUUID(), "janus.role", "role.created", "role",
                "{\"roleId\":1}", clock.now(), null);

        assertThat(sealed.open(event)).isSameAs(event);
    }
}
