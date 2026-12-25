package org.janus.modules.reliability.adapter.in.messaging;

import jakarta.annotation.Nullable;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.janus.modules.reliability.port.in.command.IReceiveCommandUseCase;
import org.janus.shared.domain.security.ApplicationTokens;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.background.Pause;
import org.janus.shared.infrastructure.security.access.RequestCaller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.stubbing.Answer;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CommandConsumer")
class CommandConsumerTest {

    private static final Caller SHOP =
            Caller.builder().type(Caller.Type.APPLICATION).applicationId(UUID.randomUUID()).build();

    @Mock
    ApplicationTokens tokens;

    @Mock
    IReceiveCommandUseCase receiveCommand;

    @Mock
    Pause pause;

    @Spy
    RequestCaller requestCaller = new RequestCaller();

    @InjectMocks
    CommandConsumer consumer;

    private static ConsumerRecord<String, String> record(@Nullable String authorization) {
        ConsumerRecord<String, String> record = new ConsumerRecord<>("janus.commands", 0, 0, "ana", "{message}");
        if (authorization != null) {
            record.headers().add("authorization", authorization.getBytes(StandardCharsets.UTF_8));
        }
        return record;
    }

    @Test
    @DisplayName("hands a command over with who sent it, who the audit log hears about too")
    void hands() {
        when(tokens.holderOf("token")).thenReturn(Optional.of(SHOP));

        consumer.receive(record("Bearer token"));

        assertThat(requestCaller.getCaller()).isEqualTo(SHOP);
        verify(receiveCommand).execute("{message}", SHOP);
        verifyNoInteractions(pause);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"token", "Basic token"})
    @DisplayName("knows nobody without a token")
    void nobody(String authorization) {
        consumer.receive(record(authorization));

        verify(receiveCommand).execute("{message}", null);
        verifyNoInteractions(tokens);
    }

    @Test
    @DisplayName("tries again when something is wrong with Janus, each time after a longer wait")
    void triesAgain() {
        doThrow(new IllegalStateException("The database is out")).doThrow(new IllegalStateException("Still"))
                .doNothing().when(receiveCommand).execute("{message}", null);

        consumer.receive(record(null));

        InOrder order = inOrder(receiveCommand, pause);
        order.verify(receiveCommand).execute("{message}", null);
        order.verify(pause).last(Duration.ofSeconds(1));
        order.verify(receiveCommand).execute("{message}", null);
        order.verify(pause).last(Duration.ofSeconds(2));
        order.verify(receiveCommand).execute("{message}", null);
        verify(receiveCommand, never()).giveUp(any(), any());
    }

    @Test
    @DisplayName("gives a command up when the fifth attempt fails, so that the others can go on")
    void givesUp() {
        doThrow(new IllegalStateException("A bug")).when(receiveCommand).execute("{message}", null);

        consumer.receive(record(null));

        verify(receiveCommand, times(5)).execute("{message}", null);
        verify(receiveCommand).giveUp("{message}", null);
    }

    @Test
    @DisplayName("loses no command while the database is out")
    void holdsOn() {
        doThrow(new IllegalStateException("The database is out")).when(receiveCommand).giveUp(any(), any());
        doAnswer(new Answer<Void>() {
            private int calls;

            @Override
            public Void answer(InvocationOnMock call) {
                if (++calls <= 5) {
                    throw new IllegalStateException("The database is out");
                }
                return null;
            }
        }).when(receiveCommand).execute("{message}", null);

        consumer.receive(record(null));

        verify(receiveCommand, times(6)).execute("{message}", null);
        verify(receiveCommand).giveUp("{message}", null);
    }
}
