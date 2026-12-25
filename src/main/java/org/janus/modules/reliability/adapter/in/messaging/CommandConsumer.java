package org.janus.modules.reliability.adapter.in.messaging;

import io.smallrye.common.annotation.Blocking;
import io.smallrye.reactive.messaging.kafka.KafkaRecord;
import io.smallrye.reactive.messaging.kafka.api.OutgoingKafkaRecordMetadata;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.control.ActivateRequestContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.header.Headers;
import org.eclipse.microprofile.reactive.messaging.Acknowledgment;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.eclipse.microprofile.reactive.messaging.Metadata;
import org.janus.modules.reliability.domain.command.CommandMessage;
import org.janus.modules.reliability.domain.command.CommandOutcome;
import org.janus.modules.reliability.domain.command.CommandTopics;
import org.janus.modules.reliability.port.in.command.IReceiveCommandUseCase;
import org.janus.shared.domain.retry.DoublingDelay;
import org.janus.shared.domain.security.ApplicationTokens;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.background.Pause;
import org.janus.shared.infrastructure.security.access.BearerToken;
import org.janus.shared.infrastructure.security.access.RequestCaller;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Takes the commands that applications send through Kafka, one after the other. Each one has the access token of the
 * application in the header {@code authorization}, as a request to the API has.
 * <p>
 * Kafka forgets a command only when it is safe somewhere else: done, in a topic where it waits, or with the dead
 * letters. One that is left alone comes again, here or in another instance.
 */
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class CommandConsumer {

    private static final String AUTHORIZATION = "authorization";

    /**
     * What the headers begin with that say how often a command was tried. Only Janus writes them.
     */
    private static final String RETRY_HEADERS = "delayed-retry-";
    private static final DoublingDelay WAIT = new DoublingDelay(Duration.ofSeconds(1), Duration.ofMinutes(1));

    private final ApplicationTokens tokens;
    private final IReceiveCommandUseCase receiveCommand;
    private final CommandTopics topics;
    private final CommandPartitions partitions;
    private final RequestCaller requestCaller;
    private final Pause pause;

    @Incoming("commands")
    @Blocking
    @Acknowledgment(Acknowledgment.Strategy.MANUAL)
    @ActivateRequestContext
    public CompletionStage<Void> receive(KafkaRecord<String, String> record) {
        CommandMessage message = new CommandMessage(
                record.getKey(), record.getPayload(), topics.waitsIn(record.getTopic()));
        if (message.waits() == 0) {
            forgetRetries(record.getHeaders());
        }
        int attempt = 1;
        while (!pause.isStopping() && !partitions.isGone(record.getTopic(), record.getPartition())) {
            try {
                requestCaller.setCaller(senderOf(record, message));
                return settle(record, receiveCommand.execute(message, requestCaller.getCaller()));
            } catch (RuntimeException problem) {
                log.warn("Attempt {} to take a command failed. No other one would work, so Janus takes none until "
                        + "this one does", attempt, problem);
                pause.passes(WAIT.after(attempt));
                attempt++;
            }
        }
        return CompletableFuture.completedStage(null);
    }

    private CompletionStage<Void> settle(KafkaRecord<String, String> record, CommandOutcome outcome) {
        return switch (outcome.state()) {
            case ANSWERED -> record.ack();
            case WAITS -> {
                move(record, topics.nameOf(outcome.nextWait()), outcome.reason());
                yield CompletableFuture.completedStage(null);
            }
            case DEAD -> bury(record, outcome.reason());
        };
    }

    /**
     * An operator finds the command at {@code /v1/dead-letter} even when Kafka does not take it here.
     */
    private CompletionStage<Void> bury(KafkaRecord<String, String> record, String reason) {
        record.getHeaders().remove(AUTHORIZATION);
        try {
            move(record, topics.deadLetters(), reason);
            return CompletableFuture.completedStage(null);
        } catch (RuntimeException problem) {
            log.error("Kafka does not take a dead command in {}", topics.deadLetters(), problem);
            return record.ack();
        }
    }

    /**
     * Waits until the command is there, and then Kafka forgets it here.
     */
    private static void move(KafkaRecord<String, String> record, String topic, String reason) {
        Metadata destination = Metadata.of(OutgoingKafkaRecordMetadata.builder().withTopic(topic).build());
        record.nack(new CommandNotDoneException(reason), destination).toCompletableFuture().join();
    }

    private @Nullable Caller senderOf(KafkaRecord<String, String> record, CommandMessage message) {
        Header header = record.getHeaders().lastHeader(AUTHORIZATION);
        String token = header == null ? null : BearerToken.in(new String(header.value(), StandardCharsets.UTF_8));
        if (token == null) {
            return null;
        }
        return tokens.holderOf(token)
                .or(() -> tokens.formerHolderOf(token).filter(sender -> receiveCommand.isWaiting(message, sender)))
                .orElse(null);
    }

    private static void forgetRetries(Headers headers) {
        Arrays.stream(headers.toArray())
                .map(Header::key)
                .filter(key -> key.startsWith(RETRY_HEADERS))
                .forEach(headers::remove);
    }
}
