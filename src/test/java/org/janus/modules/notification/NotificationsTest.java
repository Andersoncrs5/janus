package org.janus.modules.notification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.notification.domain.message.Channel;
import org.janus.modules.reliability.port.in.outbox.IPublishEventsUseCase;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.support.BaseTest;
import org.janus.support.KafkaTopics;
import org.janus.support.NotifyProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestProfile(NotifyProfile.class)
@Tag("integration")
@DisplayName("Notifications for another system")
class NotificationsTest extends BaseTest {

    @Inject
    IPublishEventsUseCase publishEvents;

    @Inject
    MockMailbox mailbox;

    @Inject
    JdbcExecutor jdbc;

    @Inject
    ObjectMapper mapper;

    @ConfigProperty(name = "kafka.bootstrap.servers")
    String servers;

    private JsonNode firstMessage(String topic, String userId) throws JsonProcessingException {
        publishEvents.execute(Set.of());
        return mapper.readTree(KafkaTopics.recordsAbout(servers, topic, userId, 1).getFirst().value());
    }

    @Test
    @DisplayName("bring the link that confirms an address, in a topic of its own, and Janus sends no e-mail")
    void link() throws JsonProcessingException {
        TokenResponse ana = createUserHTTP();
        String email = ana.user().getEmail();

        JsonNode message = firstMessage("janus.email-link.notify", ana.user().getId().toString());

        assertThat(message.path("type").asText()).isEqualTo("org.janus.notification.email-link");
        JsonNode data = message.path("data");
        assertThat(data.path("template").asText()).isEqualTo("confirm-email");
        assertThat(data.at("/recipient/email").asText()).isEqualTo(email);
        assertThat(OffsetDateTime.parse(data.path("expiresAt").asText())).isAfter(OffsetDateTime.now());
        String link = data.at("/content/action/link").asText();
        given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID())
                .body(Map.of("token", link.substring(link.indexOf("token=") + "token=".length())))
                .when().post("/v1/auth/email-verification/complete")
                .then().statusCode(200);
        assertThat(mailbox.getMailsSentTo(email)).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = Channel.class, names = {"PUSH", "IN_APP"})
    @DisplayName("tell what happened to an account whose address nobody confirmed, but not by e-mail: ")
    void news(Channel channel) throws JsonProcessingException {
        TokenResponse ana = createUserHTTP();
        String id = ana.user().getId().toString();

        addAuthenticatorHTTP(ana);

        JsonNode message = firstMessage(channel.type().replace("notification.", "janus.") + ".notify", id);
        assertThat(message.path("type").asText()).isEqualTo("org.janus." + channel.type());
        assertThat(message.at("/data/template").asText()).isEqualTo("second-factor-enabled");
        assertThat(message.at("/data/recipient")).isEqualTo(mapper.createObjectNode().put("userId", id));
    }

    @Test
    @DisplayName("wait in the database without telling anybody the link")
    void sealed() {
        TokenResponse ana = createUserHTTP();

        List<String> waiting = jdbc.list(new SqlStatement(
                "SELECT data::text AS data FROM outbox WHERE type = 'notification.email-link' AND subject = ?",
                List.of(ana.user().getId().toString())), row -> row.getString("data"));

        assertThat(waiting).allSatisfy(data -> assertThat(data).startsWith("\"v1.").doesNotContain("token"));
    }
}
