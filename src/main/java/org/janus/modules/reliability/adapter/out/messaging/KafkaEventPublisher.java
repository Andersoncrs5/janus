package org.janus.modules.reliability.adapter.out.messaging;

import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.propagation.TextMapGetter;
import io.smallrye.reactive.messaging.MutinyEmitter;
import io.smallrye.reactive.messaging.TracingMetadata;
import io.smallrye.reactive.messaging.kafka.api.OutgoingKafkaRecordMetadata;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.common.InvalidRecordException;
import org.apache.kafka.common.errors.RecordTooLargeException;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Message;
import org.eclipse.microprofile.reactive.messaging.Metadata;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.out.EventPublisher;
import org.janus.modules.reliability.port.out.EventPublisher.Answer;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

@Slf4j
@ApplicationScoped
public class KafkaEventPublisher implements EventPublisher {

    private static final Duration PATIENCE = Duration.ofSeconds(25);

    /**
     * What is wrong with the event itself. Anything else, such as a topic that does not exist, may still get better.
     */
    private static final Set<Class<? extends Throwable>> HOPELESS =
            Set.of(RecordTooLargeException.class, InvalidRecordException.class, SerializationException.class);

    private static final TextMapGetter<OutboxEvent> TRACE = new TextMapGetter<>() {
        @Override
        public Iterable<String> keys(OutboxEvent event) {
            return List.of("traceparent");
        }

        @Override
        public @Nullable String get(@Nullable OutboxEvent event, String key) {
            return "traceparent".equals(key) && event != null ? event.traceparent() : null;
        }
    };

    private final MutinyEmitter<String> emitter;
    private final JsonCodec json;
    private final TokenProperties tokens;

    KafkaEventPublisher(@Channel("events") MutinyEmitter<String> emitter, JsonCodec json, TokenProperties tokens) {
        this.emitter = emitter;
        this.json = json;
        this.tokens = tokens;
    }

    /**
     * The first event of each topic goes alone, so that a topic with a problem is noticed before all of its events wait
     * for it in turns.
     */
    @Override
    public Answer publish(List<OutboxEvent> events) {
        Map<String, List<OutboxEvent>> topics = events.stream()
                .collect(Collectors.groupingBy(OutboxEvent::topic, LinkedHashMap::new, Collectors.toList()));
        Map<String, CompletableFuture<Void>> first = new HashMap<>();
        topics.forEach((topic, waiting) -> first.put(topic, send(waiting.getFirst())));

        Answer answer = new Answer(new ArrayList<>(), new HashMap<>());
        topics.forEach((topic, waiting) -> {
            if (isOver(waiting.getFirst(), first.get(topic), answer)) {
                sendInOrder(waiting.subList(1, waiting.size()), answer);
            }
        });
        return answer;
    }

    /**
     * Goes on until the first event that has to go again.
     */
    private void sendInOrder(List<OutboxEvent> events, Answer answer) {
        List<CompletableFuture<Void>> sending = events.stream().map(this::send).toList();
        int next = 0;
        while (next < sending.size() && isOver(events.get(next), sending.get(next), answer)) {
            next++;
        }
    }

    private CompletableFuture<Void> send(OutboxEvent event) {
        return emitter.sendMessage(Message.of(json.write(CloudEvent.of(event, tokens.issuer())), Metadata.of(
                        OutgoingKafkaRecordMetadata.<String>builder()
                                .withTopic(event.topic())
                                .withKey(event.subject())
                                .withHeaders(new RecordHeaders().add("content-type",
                                        CloudEvent.CONTENT_TYPE.getBytes(StandardCharsets.UTF_8)))
                                .build(),
                        TracingMetadata.withCurrent(contextOf(event)))))
                .subscribeAsCompletionStage();
    }

    /**
     * @return whether nobody has to send the event again
     */
    private static boolean isOver(OutboxEvent event, CompletableFuture<Void> sending, Answer answer) {
        try {
            sending.get(PATIENCE.toMillis(), TimeUnit.MILLISECONDS);
            answer.taken().add(event);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException e) {
            Throwable problem = e.getCause();
            if (HOPELESS.contains(problem.getClass())) {
                answer.refused().put(event, problem.getMessage());
                return true;
            }
            return waits(event, problem);
        } catch (TimeoutException e) {
            return waits(event, e);
        }
    }

    private static boolean waits(OutboxEvent event, Throwable problem) {
        log.warn("Kafka did not take an event for {}, which goes again later: {}",
                event.topic(), String.valueOf(problem));
        return false;
    }

    /**
     * Puts the message in the trace of the request that caused the event, which ended before.
     */
    private static Context contextOf(OutboxEvent event) {
        return W3CTraceContextPropagator.getInstance().extract(Context.root(), event, TRACE);
    }
}
