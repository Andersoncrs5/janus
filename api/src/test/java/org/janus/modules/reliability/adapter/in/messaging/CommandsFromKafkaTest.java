package org.janus.modules.reliability.adapter.in.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Application;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.reliability.FragileCommands;
import org.janus.modules.reliability.application.dto.inbox.InboxFilterDTO;
import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.modules.reliability.domain.inbox.InboxStatus;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.janus.support.BaseTest;
import org.janus.support.KafkaTopics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.janus.modules.reliability.CommandSamples.TRACEPARENT;
import static org.janus.modules.reliability.CommandSamples.message;

/**
 * An application that never calls the API, except to get its token.
 */
@QuarkusTest
@Tag("integration")
@DisplayName("Commands through Kafka")
class CommandsFromKafkaTest extends BaseTest {

    @ConfigProperty(name = "kafka.bootstrap.servers")
    String servers;

    @Inject
    InboxRepository inbox;

    @Inject
    OutboxRepository outbox;

    @Inject
    JsonCodec json;

    @Inject
    FragileCommands fragile;

    private Application shop;
    private String token;

    private void registerShop(String... permissions) {
        shop = register(OAuthClientSamples.service(permissions).audiences(List.of("janus")));
        token = tokenOf(shop, permissions);
    }

    private void send(String key, String message) {
        ProducerRecord<String, String> record = new ProducerRecord<>("janus.commands", key, message);
        record.headers().add("authorization", ("Bearer " + token).getBytes(StandardCharsets.UTF_8));
        record.headers().add("traceparent", TRACEPARENT.getBytes(StandardCharsets.UTF_8));
        Map<String, Object> settings = Map.of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, servers);
        try (KafkaProducer<String, String> producer =
                     new KafkaProducer<>(settings, new StringSerializer(), new StringSerializer())) {
            producer.send(record).get(20, TimeUnit.SECONDS);
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            throw new AssertionError(e);
        }
    }

    private String breaks(UUID thing, String step, int failures) {
        String id = UUID.randomUUID().toString();
        send(thing.toString(), message(id, FragileCommands.TYPE,
                "{\"thing\": \"%s\", \"step\": \"%s\", \"failures\": %d}".formatted(thing, step, failures)));
        return id;
    }

    private InboxMessage settled(String messageId) {
        await().atMost(Duration.ofSeconds(30)).until(() -> arrived(messageId).status() != InboxStatus.WAITING);
        return arrived(messageId);
    }

    private ConsumerRecord<String, String> dead(String key) {
        return KafkaTopics.recordsAbout(servers, "janus.commands.dlt", key, 1).getFirst();
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        return new String(record.headers().lastHeader(name).value(), StandardCharsets.UTF_8);
    }

    private InboxMessage arrived(String messageId) {
        InboxFilterDTO filter = new InboxFilterDTO();
        filter.setMessageId(messageId);
        await().atMost(Duration.ofSeconds(30)).until(() -> !inbox.findAll(filter).getContent().isEmpty());
        return inbox.findAll(filter).getContent().getFirst();
    }

    private JsonNode heard(String type, String commandId) {
        return outbox.findOldest(Integer.MAX_VALUE, Set.of()).stream()
                .filter(event -> event.type().equals(type) && event.subject().equals(commandId))
                .map(event -> json.read(event.data(), JsonNode.class))
                .reduce((_, _) -> {
                    throw new AssertionError("The application hears it twice");
                }).orElseThrow(() -> new AssertionError("The application does not hear " + type));
    }

    @Test
    @DisplayName("create a user once, however often they come, and the audit log knows which application it was")
    void createsUser() {
        registerShop("users:create");
        String email = UUID.randomUUID() + "@example.org";
        String order = UUID.randomUUID().toString();
        String message = message(order, "org.janus.user.create",
                "{\"email\": \"" + email + "\", \"fullName\": \"Ana\"}");

        send(email, message);
        send(email, message);
        InboxMessage received = arrived(order);

        UserEntity user = userRepository.findByEmail(email).orElseThrow();
        assertThat(received)
                .returns(shop.client().getId(), InboxMessage::senderId)
                .returns(InboxStatus.COMPLETED, InboxMessage::status)
                .returns(user.getId(), InboxMessage::resultId);
        assertThat(RequestTrace.idOf(received.traceparent())).isEqualTo(RequestTrace.idOf(TRACEPARENT));
        as(loginMasterHTTP()).get("/v1/audit-log?event=user.created&subject=" + user.getId()).then().statusCode(200)
                .body("content", hasSize(1))
                .body("content[0].actorType", equalTo("APPLICATION"))
                .body("content[0].actorId", equalTo(shop.client().getId().toString()))
                .body("content[0].traceId", equalTo(RequestTrace.idOf(TRACEPARENT)));

        String last = UUID.randomUUID().toString();
        send(email, message(last, "org.janus.door.open", "{}"));
        arrived(last);
        assertThat(heard("command-result.completed", order).get("resultId").asText())
                .isEqualTo(user.getId().toString());
    }

    @Test
    @DisplayName("that the application may not do wait for an operator, who does them")
    void refused() {
        registerShop("users:create");
        UserEntity user = initUser();
        String order = UUID.randomUUID().toString();

        send("x", message(order, "org.janus.user.deactivate", "{\"userId\": \"" + user.getId() + "\"}"));
        InboxMessage received = arrived(order);

        assertThat(received)
                .returns(InboxStatus.REFUSED, InboxMessage::status)
                .returns("forbidden", InboxMessage::code)
                .returns("This needs the permission users:update", InboxMessage::reason);
        assertThat(heard("command-result.refused", order).get("code").asText()).isEqualTo("forbidden");
        assertThat(userRepository.findById(user.getId()).orElseThrow().getIsActive()).isTrue();

        as(loginMasterHTTP()).post("/v1/dead-letter/" + received.id() + "/resend").then().statusCode(200);

        assertThat(userRepository.findById(user.getId()).orElseThrow().getIsActive()).isFalse();
        assertThat(inbox.findById(received.id()).orElseThrow().status()).isEqualTo(InboxStatus.COMPLETED);
        assertThat(heard("command-result.completed", order).get("resultId").asText())
                .isEqualTo(user.getId().toString());
    }

    @Test
    @DisplayName("of nobody are refused")
    void stranger() {
        token = "not.a.token";
        String order = UUID.randomUUID().toString();

        send("x", message(order, "org.janus.user.create", "{\"email\": \"x@example.org\"}"));

        assertThat(arrived(order))
                .returns(null, InboxMessage::senderId)
                .returns("invalid_token", InboxMessage::code);
    }

    @Test
    @DisplayName("wait and come back when something is wrong with Janus, and those behind them keep the order")
    void waits() {
        registerShop("users:create");
        UUID thing = UUID.randomUUID();
        UUID another = UUID.randomUUID();

        String first = breaks(thing, "first", 2);
        String second = breaks(thing, "second", 0);
        String third = breaks(another, "alone", 0);

        assertThat(settled(second)).returns(InboxStatus.COMPLETED, InboxMessage::status);
        assertThat(settled(first))
                .returns(InboxStatus.COMPLETED, InboxMessage::status)
                .returns(2, InboxMessage::waits)
                .returns(null, InboxMessage::keyHash);
        assertThat(settled(third)).as("one with another key does not wait").returns(0, InboxMessage::waits);
        assertThat(fragile.attemptsFor(thing)).containsExactly("first", "first", "first", "second");
        assertThat(heard("command-result.completed", first).get("resultId").asText()).isEqualTo(thing.toString());
    }

    @Test
    @DisplayName("that never work end with the dead letters, in Kafka and for the operators")
    void dies() {
        registerShop("users:create");
        UUID thing = UUID.randomUUID();

        String order = breaks(thing, "only", 99);

        assertThat(settled(order))
                .returns(InboxStatus.REFUSED, InboxMessage::status)
                .returns("internal_server_error", InboxMessage::code)
                .returns(2, InboxMessage::waits);
        assertThat(fragile.attemptsFor(thing)).hasSize(3);
        assertThat(heard("command-result.refused", order).get("code").asText()).isEqualTo("internal_server_error");

        ConsumerRecord<String, String> dead = dead(thing.toString());
        assertThat(dead.value()).contains(order);
        assertThat(header(dead, "delayed-retry-reason")).isEqualTo("Something went wrong in Janus");
        assertThat(header(dead, "delayed-retry-topic")).as("where it came from first").isEqualTo("janus.commands");
        assertThat(RequestTrace.idOf(header(dead, "traceparent"))).isEqualTo(RequestTrace.idOf(TRACEPARENT));
        assertThat(dead.headers().lastHeader("authorization")).as("nobody needs the token anymore").isNull();
    }

    @Test
    @DisplayName("that nobody can read end with the dead letters at once")
    void unreadable() {
        registerShop("users:create");
        String key = UUID.randomUUID().toString();

        send(key, "What is this?");

        ConsumerRecord<String, String> dead = dead(key);
        assertThat(dead.value()).isEqualTo("What is this?");
        assertThat(header(dead, "delayed-retry-reason")).isEqualTo("The message is no CloudEvent in JSON");
        assertThat(header(dead, "delayed-retry-topic")).isEqualTo("janus.commands");
    }
}
