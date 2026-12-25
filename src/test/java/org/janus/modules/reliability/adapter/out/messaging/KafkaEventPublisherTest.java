package org.janus.modules.reliability.adapter.out.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.mockito.InjectSpy;
import jakarta.inject.Inject;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.Published;
import org.janus.modules.reliability.port.in.outbox.IPublishEventsUseCase;
import org.janus.modules.reliability.port.out.EventPublisher.Answer;
import org.janus.modules.reliability.port.out.EventPublisher;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@QuarkusTest
@DisplayName("KafkaEventPublisher")
class KafkaEventPublisherTest extends BaseTest {

    @Inject
    EventPublisher publisher;

    @Inject
    IPublishEventsUseCase publishEvents;

    @Inject
    ObjectMapper objectMapper;

    @InjectSpy
    JsonCodec json;

    @ConfigProperty(name = "kafka.bootstrap.servers")
    String servers;

    private List<ConsumerRecord<String, String>> recordsAbout(String topic, String subject, int count) {
        Map<String, Object> settings = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, servers,
                ConsumerConfig.GROUP_ID_CONFIG, UUID.randomUUID().toString(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        List<ConsumerRecord<String, String>> found = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer =
                     new KafkaConsumer<>(settings, new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(topic));
            await().atMost(Duration.ofSeconds(20)).until(() -> {
                consumer.poll(Duration.ofMillis(200)).forEach(it -> {
                    if (subject.equals(it.key())) {
                        found.add(it);
                    }
                });
                return found.size() >= count;
            });
        }
        return found;
    }

    private static OutboxEvent event(String topic, String subject, int times) {
        return new OutboxEvent(UUID.randomUUID(), topic, "door.opened", subject, "{\"times\": " + times + "}",
                OffsetDateTime.parse("2030-01-01T10:00:00.123456Z"),
                "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01");
    }

    @Test
    @DisplayName("sends each event as a CloudEvent, in order and under the key of what it is about")
    void sends() throws Exception {
        String door = UUID.randomUUID().toString();
        List<OutboxEvent> events = IntStream.range(0, 20).mapToObj(n -> event("janus.door", door, n)).toList();

        assertThat(publisher.publish(events)).isEqualTo(new Answer(events, Map.of()));

        List<ConsumerRecord<String, String>> records = recordsAbout("janus.door", door, 20);
        assertThat(records).extracting(it -> objectMapper.readTree(it.value()).at("/data/times").asInt())
                .containsExactlyElementsOf(IntStream.range(0, 20).boxed().toList());
        assertThat(objectMapper.readTree(records.getFirst().value())).isEqualTo(objectMapper.readTree("""
                {
                  "specversion": "1.0",
                  "id": "%s",
                  "source": "http://localhost:8081",
                  "type": "org.janus.door.opened",
                  "subject": "%s",
                  "time": "2030-01-01T10:00:00.123456Z",
                  "datacontenttype": "application/json",
                  "data": {"times": 0}
                }""".formatted(events.getFirst().id(), door)));
        assertThat(header(records.getFirst(), "content-type")).isEqualTo("application/cloudevents+json; charset=UTF-8");
        assertThat(header(records.getFirst(), "traceparent")).as("the trace of the request goes on")
                .startsWith("00-0af7651916cd43dd8448eb211c80319c-");
    }

    @Test
    @DisplayName("goes on with the other topics when one of them does not work, and keeps the order in each")
    void oneTopicWithProblems() {
        String door = UUID.randomUUID().toString();
        OutboxEvent first = event("janus.door", door, 1);
        OutboxEvent lost = event("this is no topic!", door, 2);
        OutboxEvent alsoLost = event("this is no topic!", door, 3);
        OutboxEvent last = event("janus.door", door, 4);

        assertThat(publisher.publish(List.of(lost, first, alsoLost, last)))
                .as("somebody may still fix the topic")
                .isEqualTo(new Answer(List.of(first, last), Map.of()));
        assertThat(publisher.publish(List.of())).isEqualTo(new Answer(List.of(), Map.of()));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    @DisplayName("says which event Kafka never takes, and goes on with the ones after it")
    void neverTaken(int position) {
        String door = UUID.randomUUID().toString();
        OutboxEvent huge = new OutboxEvent(UUID.randomUUID(), "janus.door", "door.opened", door,
                "{\"noise\": \"" + "x".repeat(2_000_000) + "\"}", OffsetDateTime.parse("2030-01-01T10:00:00Z"), null);
        List<OutboxEvent> events = new ArrayList<>(List.of(
                event("janus.door", door, 1), event("janus.door", door, 2), event("janus.door", door, 3)));
        events.add(position, huge);

        Answer answer = publisher.publish(events);

        assertThat(answer.taken()).hasSize(3).doesNotContain(huge);
        assertThat(answer.refused()).containsOnlyKeys(huge)
                .hasEntrySatisfying(huge, reason -> assertThat(reason).contains("larger than"));
        assertThat(recordsAbout("janus.door", door, 3)).hasSize(3);
    }

    private static String header(ConsumerRecord<String, String> it, String name) {
        return new String(it.headers().lastHeader(name).value(), StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("leaves the transaction alone, which would otherwise follow the answers of Kafka to another thread")
    void withoutTransaction() {
        List<Boolean> isActive = new ArrayList<>();
        doAnswer(call -> {
            isActive.add(QuarkusTransaction.isActive());
            return call.callRealMethod();
        }).when(json).write(any(CloudEvent.class));

        Answer answer = QuarkusTransaction.requiringNew().call(() ->
                publisher.publish(List.of(event("janus.door", UUID.randomUUID().toString(), 1))));

        assertThat(answer.taken()).hasSize(1);
        assertThat(isActive).containsExactly(false);
    }

    @Test
    @DisplayName("tells other systems about a new user, and about the role that came with it in another topic")
    void fromTheOutbox() {
        String user = createUserHTTP().user().getId().toString();

        Published published;
        do {
            published = publishEvents.execute(Set.of());
        } while (published.more());

        assertThat(recordsAbout("janus.user", user, 1)).first()
                .satisfies(it -> assertThat(it.value()).contains("org.janus.user.created", user));
        assertThat(recordsAbout("janus.user-role", user, 1)).first()
                .satisfies(it -> assertThat(it.value()).contains("org.janus.user-role.created", user));
    }
}
