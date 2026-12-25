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
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Message;
import org.eclipse.microprofile.reactive.messaging.Metadata;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.out.EventPublisher;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

@Slf4j
@ApplicationScoped
public class KafkaEventPublisher implements EventPublisher {

    private static final Duration PATIENCE = Duration.ofSeconds(25);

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
    public List<OutboxEvent> publish(List<OutboxEvent> events) {
        Map<String, List<OutboxEvent>> topics = events.stream()
                .collect(Collectors.groupingBy(OutboxEvent::topic, LinkedHashMap::new, Collectors.toList()));
        Map<String, CompletableFuture<Void>> first = new HashMap<>();
        topics.forEach((topic, waiting) -> first.put(topic, send(waiting.getFirst())));

        List<OutboxEvent> taken = new ArrayList<>();
        topics.forEach((topic, waiting) -> {
            if (isSafe(topic, first.get(topic))) {
                taken.add(waiting.getFirst());
                taken.addAll(sendInOrder(topic, waiting.subList(1, waiting.size())));
            }
        });
        return taken;
    }

    /**
     * @return the events before the first one that has to go again
     */
    private List<OutboxEvent> sendInOrder(String topic, List<OutboxEvent> events) {
        List<CompletableFuture<Void>> sending = events.stream().map(this::send).toList();
        int safe = 0;
        while (safe < sending.size() && isSafe(topic, sending.get(safe))) {
            safe++;
        }
        return events.subList(0, safe);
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

    private boolean isSafe(String topic, CompletableFuture<Void> sending) {
        try {
            sending.get(PATIENCE.toMillis(), TimeUnit.MILLISECONDS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException | TimeoutException e) {
            log.warn("Kafka did not take an event for {}, which goes again later: {}",
                    topic, String.valueOf(e.getCause()));
            return false;
        }
    }

    /**
     * Puts the message in the trace of the request that caused the event, which ended before.
     */
    private static Context contextOf(OutboxEvent event) {
        return W3CTraceContextPropagator.getInstance().extract(Context.root(), event, TRACE);
    }
}
