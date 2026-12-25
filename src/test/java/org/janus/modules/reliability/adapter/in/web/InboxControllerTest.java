package org.janus.modules.reliability.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.modules.reliability.domain.inbox.InboxStatus;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.janus.modules.reliability.CommandSamples.TRACEPARENT;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/inbox")
class InboxControllerTest extends BaseTest {

    @Inject
    InboxRepository inbox;

    @Test
    @DisplayName("shows operators what applications asked for, and what became of it")
    void shows() {
        InboxMessage message = InboxMessage.builder().id(UUID.randomUUID()).senderId(UUID.randomUUID())
                .messageId("order-1").source("https://shop.example.org").type("door.open")
                .status(InboxStatus.REFUSED).code("conflict").reason("It is open").waits(3)
                .receivedAt(OffsetDateTime.now()).traceparent(TRACEPARENT)
                .build();
        inbox.insert(message);
        TokenResponse operator = createOperatorHTTP("inbox:read");

        as(operator).get("/v1/inbox?status=REFUSED&senderId=" + message.senderId()).then().statusCode(200)
                .body("content", hasSize(1))
                .body("content[0].id", equalTo(message.id().toString()))
                .body("content[0].messageId", equalTo("order-1"))
                .body("content[0].reason", equalTo("It is open"))
                .body("content[0].waits", equalTo(3))
                .body("content[0].traceId", equalTo("0af7651916cd43dd8448eb211c80319c"));
        as(operator).get("/v1/inbox/" + message.id()).then().statusCode(200)
                .body("data.type", equalTo("door.open"));
        as(operator).get("/v1/inbox/" + UUID.randomUUID()).then().statusCode(404);
    }
}
