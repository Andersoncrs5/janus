package org.janus.modules.reliability.adapter.in.messaging;

import io.smallrye.reactive.messaging.kafka.KafkaRecord;
import io.smallrye.reactive.messaging.kafka.api.OutgoingKafkaRecordMetadata;
import jakarta.annotation.Nullable;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.eclipse.microprofile.reactive.messaging.Metadata;
import org.janus.modules.reliability.domain.command.CommandMessage;
import org.janus.modules.reliability.domain.command.CommandOutcome;
import org.janus.modules.reliability.domain.command.CommandTopics;
import org.janus.modules.reliability.port.in.command.IReceiveCommandUseCase;
import org.janus.shared.domain.security.ApplicationTokens;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.background.Pause;
import org.janus.shared.infrastructure.security.access.RequestCaller;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CommandConsumer")
class CommandConsumerTest {

    private static final String TOPIC = "janus.commands";
    private static final Caller SHOP =
            Caller.builder().type(Caller.Type.APPLICATION).applicationId(UUID.randomUUID()).build();
    private static final CommandMessage MESSAGE = new CommandMessage("ana", "{message}", 0);

    @Mock
    ApplicationTokens tokens;

    @Mock
    IReceiveCommandUseCase receiveCommand;

    @Mock
    CommandPartitions partitions;

    @Mock
    Pause pause;

    @Mock
    KafkaRecord<String, String> record;

    @Spy
    CommandTopics topics = new CommandTopics(List.of("retry_10000", "retry_60000"), "dlt");

    @Spy
    RequestCaller requestCaller = new RequestCaller();

    @InjectMocks
    CommandConsumer consumer;

    @Captor
    ArgumentCaptor<Throwable> reason;

    @Captor
    ArgumentCaptor<Metadata> destination;

    private final RecordHeaders headers = new RecordHeaders();

    @BeforeEach
    void setUp() {
        comesFrom(TOPIC);
        lenient().when(record.getKey()).thenReturn("ana");
        lenient().when(record.getPayload()).thenReturn("{message}");
        lenient().when(record.getHeaders()).thenReturn(headers);
        lenient().when(record.ack()).thenReturn(CompletableFuture.completedStage(null));
        lenient().when(record.nack(any(), any())).thenReturn(CompletableFuture.completedStage(null));
    }

    private void comesFrom(String topic) {
        lenient().when(record.getTopic()).thenReturn(topic);
    }

    private void header(String name, String value) {
        headers.add(name, value.getBytes(StandardCharsets.UTF_8));
    }

    private void comesOut(CommandMessage message, @Nullable Caller sender, CommandOutcome outcome) {
        when(receiveCommand.execute(message, sender)).thenReturn(outcome);
    }

    private String movedTo() {
        verify(record).nack(reason.capture(), destination.capture());
        return destination.getValue().get(OutgoingKafkaRecordMetadata.class).orElseThrow().getTopic();
    }

    @Nested
    @DisplayName("Who sent it")
    class Sender {

        @Test
        @DisplayName("is the application with the token, who the audit log hears about too")
        void application() {
            header("authorization", "Bearer token");
            when(tokens.holderOf("token")).thenReturn(Optional.of(SHOP));
            comesOut(MESSAGE, SHOP, CommandOutcome.answered());

            assertThat(consumer.receive(record)).isCompleted();

            assertThat(requestCaller.getCaller()).isEqualTo(SHOP);
            verify(record).ack();
            verify(record, never()).nack(any(), any());
            verify(tokens, never()).formerHolderOf(any());
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"token", "Basic token"})
        @DisplayName("is nobody without a token")
        void nobody(String authorization) {
            if (authorization != null) {
                header("authorization", authorization);
            }
            comesOut(MESSAGE, null, CommandOutcome.answered());

            consumer.receive(record);

            verify(receiveCommand).execute(MESSAGE, null);
            verifyNoInteractions(tokens);
        }

        @Test
        @DisplayName("is the application whose token worked when the command came, and is over after the wait")
        void overMeanwhile() {
            comesFrom("retry_60000");
            header("authorization", "Bearer token");
            CommandMessage waited = new CommandMessage("ana", "{message}", 2);
            when(tokens.holderOf("token")).thenReturn(Optional.empty());
            when(tokens.formerHolderOf("token")).thenReturn(Optional.of(SHOP));
            when(receiveCommand.isWaiting(waited, SHOP)).thenReturn(true);
            comesOut(waited, SHOP, CommandOutcome.answered());

            consumer.receive(record);

            verify(receiveCommand).execute(waited, SHOP);
        }

        @Test
        @DisplayName("is nobody when the token was over before the command came")
        void overBefore() {
            header("authorization", "Bearer token");
            when(tokens.holderOf("token")).thenReturn(Optional.empty());
            when(tokens.formerHolderOf("token")).thenReturn(Optional.of(SHOP));
            comesOut(MESSAGE, null, CommandOutcome.answered());

            consumer.receive(record);

            verify(receiveCommand).execute(MESSAGE, null);
        }
    }

    @Nested
    @DisplayName("Where it goes")
    class Destination {

        @Test
        @DisplayName("is the topic of the next wait when something is wrong with Janus")
        void waits() {
            header("authorization", "Bearer token");
            when(tokens.holderOf("token")).thenReturn(Optional.of(SHOP));
            comesOut(MESSAGE, SHOP, CommandOutcome.waits(2, "Something went wrong in Janus"));

            assertThat(consumer.receive(record)).isCompleted();

            assertThat(movedTo()).isEqualTo("retry_60000");
            assertThat(reason.getValue()).hasMessage("Something went wrong in Janus").hasNoCause();
            assertThat(headers.lastHeader("authorization")).as("it needs the token again").isNotNull();
            verify(record, never()).ack();
        }

        @Test
        @DisplayName("is the topic of the dead letters when nobody can do it, without the token")
        void dies() {
            header("authorization", "Bearer token");
            when(tokens.holderOf("token")).thenReturn(Optional.of(SHOP));
            comesOut(MESSAGE, SHOP, CommandOutcome.dead("The message is no CloudEvent in JSON"));

            assertThat(consumer.receive(record)).isCompleted();

            assertThat(movedTo()).isEqualTo("dlt");
            assertThat(reason.getValue()).hasMessage("The message is no CloudEvent in JSON");
            assertThat(headers.lastHeader("authorization")).isNull();
        }

        @Test
        @DisplayName("is not worth waiting for when Kafka does not take a dead one, which the database has")
        void diesQuietly() {
            comesOut(MESSAGE, null, CommandOutcome.dead("Unreadable"));
            when(record.nack(any(), any())).thenReturn(
                    CompletableFuture.failedStage(new IllegalStateException("No such topic")));

            assertThat(consumer.receive(record)).isCompleted();

            verify(record).ack();
            verify(receiveCommand).execute(MESSAGE, null);
        }

        @Test
        @DisplayName("does not depend on what the application says about earlier attempts")
        void forged() {
            header("delayed-retry-count", "many");
            header("delayed-retry-original-timestamp", "never");
            header("traceparent", "00-trace");
            comesOut(MESSAGE, null, CommandOutcome.answered());

            consumer.receive(record);

            assertThat(Arrays.stream(headers.toArray()).map(Header::key)).containsExactly("traceparent");
        }

        @Test
        @DisplayName("keeps what Janus said about earlier attempts")
        void counted() {
            comesFrom("retry_10000");
            header("delayed-retry-count", "1");
            comesOut(new CommandMessage("ana", "{message}", 1), null, CommandOutcome.answered());

            consumer.receive(record);

            assertThat(headers.lastHeader("delayed-retry-count")).isNotNull();
        }
    }

    @Nested
    @DisplayName("When not even a wait can be noted")
    class Trouble {

        private final IllegalStateException out = new IllegalStateException("The database is out");

        @Test
        @DisplayName("it tries the same command again, each time after a longer wait, so that none is lost")
        void holdsOn() {
            when(receiveCommand.execute(MESSAGE, null))
                    .thenThrow(out).thenThrow(out).thenReturn(CommandOutcome.answered());

            consumer.receive(record);

            InOrder order = inOrder(receiveCommand, pause, record);
            order.verify(receiveCommand).execute(MESSAGE, null);
            order.verify(pause).passes(Duration.ofSeconds(1));
            order.verify(receiveCommand).execute(MESSAGE, null);
            order.verify(pause).passes(Duration.ofSeconds(2));
            order.verify(receiveCommand).execute(MESSAGE, null);
            order.verify(record).ack();
        }

        @Test
        @DisplayName("it also holds on when Kafka does not take the command where it should wait")
        void kafkaOut() {
            comesOut(MESSAGE, null, CommandOutcome.waits(1, "Something went wrong in Janus"));
            when(record.nack(any(), any()))
                    .thenReturn(CompletableFuture.failedStage(new IllegalStateException("Kafka is out")))
                    .thenReturn(CompletableFuture.completedStage(null));

            consumer.receive(record);

            verify(receiveCommand, times(2)).execute(MESSAGE, null);
            verify(record, never()).ack();
        }

        @Test
        @DisplayName("it leaves the command to the next start when the application stops")
        void stops() {
            when(receiveCommand.execute(MESSAGE, null)).thenThrow(out);
            when(pause.isStopping()).thenReturn(false, true);

            assertThat(consumer.receive(record)).isCompleted();

            verify(receiveCommand).execute(MESSAGE, null);
            verify(record, never()).ack();
            verify(record, never()).nack(any(), any());
        }

        @Test
        @DisplayName("it leaves the command to the instance that has the partition now")
        void rebalanced() {
            when(receiveCommand.execute(MESSAGE, null)).thenThrow(out);
            when(partitions.isGone(TOPIC, 0)).thenReturn(false, true);

            assertThat(consumer.receive(record)).isCompleted();

            verify(receiveCommand).execute(MESSAGE, null);
            verify(record, never()).ack();
        }

        @Test
        @DisplayName("it begins nothing while the application stops: Kafka would forget the one that was left before")
        void beginsNothing() {
            when(pause.isStopping()).thenReturn(true);

            assertThat(consumer.receive(record)).isCompleted();

            verifyNoInteractions(receiveCommand);
            verify(record, never()).ack();
        }
    }
}
