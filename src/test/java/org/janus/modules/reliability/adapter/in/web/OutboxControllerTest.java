package org.janus.modules.reliability.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.OutboxStatus;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.janus.modules.reliability.CommandSamples.TRACEPARENT;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/outbox")
class OutboxControllerTest extends BaseTest {

    private static final String PATH = "/v1/outbox";

    @Inject
    OutboxRepository outbox;

    private OutboxEvent insert(String data) {
        OutboxEvent event = new OutboxEvent(UUID.randomUUID(), "janus.door", "door.opened",
                UUID.randomUUID().toString(), data, OffsetDateTime.now(), TRACEPARENT);
        outbox.insert(event);
        return event;
    }

    @Test
    @DisplayName("lists what other systems are told, without what it says")
    void lists() {
        OutboxEvent waiting = insert("{\"times\": 3}");
        OutboxEvent sent = insert("{\"times\": 4}");
        outbox.settle(List.of(sent.id()), OutboxStatus.SENT, OffsetDateTime.now());
        TokenResponse operator = createOperatorHTTP("outbox:read");

        as(operator).get(PATH + "?status=WAITING&subject=" + waiting.subject()).then().statusCode(200)
                .body("content", hasSize(1))
                .body("content[0].id", equalTo(waiting.id().toString()))
                .body("content[0].topic", equalTo("janus.door"))
                .body("content[0].type", equalTo("door.opened"))
                .body("content[0].settledAt", nullValue())
                .body("content[0].data", nullValue())
                .body("content[0].traceId", equalTo("0af7651916cd43dd8448eb211c80319c"));
        as(operator).get(PATH + "?orders=settledAt:desc,id&topic_match=STARTS_WITH&topic=janus.d&subject="
                + sent.subject()).then().statusCode(200)
                .body("content[0].status", equalTo("SENT"))
                .body("content[0].settledAt", notNullValue());
    }

    @Test
    @DisplayName("shows what an event says")
    void shows() {
        OutboxEvent event = insert("{\"times\": 3, \"door\": {\"color\": \"blue\"}}");
        TokenResponse operator = createOperatorHTTP("outbox:read");

        as(operator).get(PATH + "/" + event.id()).then().statusCode(200)
                .body("data.data.times", equalTo(3))
                .body("data.data.door.color", equalTo("blue"));
        as(operator).get(PATH + "/" + UUID.randomUUID()).then().statusCode(404);
    }

    @Test
    @DisplayName("never shows what a message for a user says, because it has links and codes")
    void hidesSecrets() {
        OutboxEvent message = insert("\"c2VjcmV0\"");

        as(createOperatorHTTP("outbox:read")).get(PATH + "/" + message.id()).then().statusCode(200)
                .body("data.status", equalTo("WAITING"))
                .body("data.data", nullValue())
                .body(not(containsString("c2VjcmV0")));
    }

    @Test
    @DisplayName("is only for who may read it")
    void forbidden() {
        as(createUserHTTP()).get(PATH).then().statusCode(403);
        as(createUserHTTP()).get(PATH + "/" + insert("{}").id()).then().statusCode(403);
    }
}
