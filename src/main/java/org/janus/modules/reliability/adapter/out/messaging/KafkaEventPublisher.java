package org.janus.modules.reliability.adapter.out.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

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
    private final ObjectMapper objectMapper;
    private final TokenProperties tokens;

    KafkaEventPublisher(@Channel("events") MutinyEmitter<String> emitter, ObjectMapper objectMapper,
                        TokenProperties tokens) {
        this.emitter = emitter;
        this.objectMapper = objectMapper;
        this.tokens = tokens;
    }

    /**
     * The first event goes alone, so that a broker that is out is noticed before all of them wait for it in turns.
     */
    @Override
    public int publish(List<OutboxEvent> events) {
        if (events.isEmpty() || !isSafe(send(events.getFirst()))) {
            return 0;
        }

        int safe = 1;
        for (CompletableFuture<Void> sending : events.stream().skip(1).map(this::send).toList()) {
            if (!isSafe(sending)) {
                return safe;
            }
            safe++;
        }
        return safe;
    }

    private CompletableFuture<Void> send(OutboxEvent event) {
        return emitter.sendMessage(Message.of(toJson(event), Metadata.of(
                        OutgoingKafkaRecordMetadata.<String>builder()
                                .withKey(event.subject())
                                .withHeaders(new RecordHeaders().add("content-type",
                                        CloudEvent.CONTENT_TYPE.getBytes(StandardCharsets.UTF_8)))
                                .build(),
                        TracingMetadata.withCurrent(contextOf(event)))))
                .subscribeAsCompletionStage();
    }

    private boolean isSafe(CompletableFuture<Void> sending) {
        try {
            sending.get(PATIENCE.toMillis(), TimeUnit.MILLISECONDS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException | TimeoutException e) {
            log.warn("Kafka did not take an event, which goes again later: {}", String.valueOf(e.getCause()));
            return false;
        }
    }

    private String toJson(OutboxEvent event) {
        try {
            return objectMapper.writeValueAsString(CloudEvent.of(event, tokens.issuer()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("The event " + event.id() + " cannot be written as JSON", e);
        }
    }

    /**
     * Puts the message in the trace of the request that caused the event, which ended before.
     */
    private static Context contextOf(OutboxEvent event) {
        return W3CTraceContextPropagator.getInstance().extract(Context.root(), event, TRACE);
    }
}
