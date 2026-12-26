package org.janus.modules.reliability.adapter.in.web;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.OutboxStatus;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.janus.modules.reliability.DeadLetterSamples.letter;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/dead-letter")
class DeadLetterControllerTest extends BaseTest {

    /**
     * What an event may say, in the order of the database.
     */
    private static final String PAYLOAD = "{\"actor\": {\"id\": null, \"type\": \"SYSTEM\"}, \"state\": null}";

    @Inject
    DeadLetters deadLetters;
    @Inject
    OutboxRepository outbox;

    private DeadLetter died(String queue, String type) {
        DeadLetter sample = letter(queue);
        DeadLetter letter = new DeadLetter(sample.id(), queue, type, sample.subject(), PAYLOAD,
                sample.reason(), sample.createdAt(), sample.diedAt(), sample.traceparent());
        QuarkusTransaction.requiringNew().run(() -> deadLetters.keep(letter));
        return letter;
    }

    private static String token(TokenResponse operator) {
        return operator.token();
    }

    @Test
    @DisplayName("shows the letters to an operator, with the trace of the request that they come from")
    void shows() {
        DeadLetter letter = died("events", "user.updated");
        String operator = token(createOperatorHTTP("dead-letters:read"));

        as(operator).get("/v1/dead-letter?queue=events&id=" + letter.id()).then().statusCode(200)
                .body("content", hasSize(1))
                .body("content[0].id", equalTo(letter.id().toString()))
                .body("content[0].reason", equalTo("It is too large"))
                .body("content[0].traceId", equalTo("0af7651916cd43dd8448eb211c80319c"))
                .body("content[0].payload", nullValue());
        as(operator).get("/v1/dead-letter/" + letter.id()).then().statusCode(200)
                .body("data.payload", equalTo(PAYLOAD));
        as(operator).get("/v1/dead-letter/" + UUID.randomUUID()).then().statusCode(404);
    }

    @Test
    @DisplayName("sends an event again, with the id that it had")
    void resends() {
        DeadLetter letter = died("events", "user.updated");
        String operator = token(createOperatorHTTP("dead-letters:resend"));

        QuarkusTransaction.requiringNew().run(() -> {
            outbox.insert(new OutboxEvent(letter.id(), "janus.user", letter.type(), letter.subject(), letter.payload(),
                    letter.createdAt(), letter.traceparent()));
            outbox.settle(List.of(letter.id()), OutboxStatus.REFUSED, letter.diedAt());
        });

        as(operator).post("/v1/dead-letter/" + letter.id() + "/resend").then().statusCode(200);

        assertThat(outbox.findOldest(Integer.MAX_VALUE, Set.of())).filteredOn(OutboxEvent::id, letter.id())
                .singleElement()
                .returns("janus.user", OutboxEvent::topic)
                .returns("user.updated", OutboxEvent::type)
                .returns("door", OutboxEvent::subject)
                .returns(PAYLOAD, OutboxEvent::data)
                .returns(letter.createdAt(), OutboxEvent::occurredAt)
                .returns(letter.traceparent(), OutboxEvent::traceparent);
        as(operator).post("/v1/dead-letter/" + letter.id() + "/resend").then().statusCode(404);
    }

    @Test
    @DisplayName("keeps an event that no topic wants anymore")
    void withoutTopic() {
        DeadLetter letter = died("events", "door.opened");

        as(token(createOperatorHTTP("dead-letters:resend")))
                .post("/v1/dead-letter/" + letter.id() + "/resend").then().statusCode(409);
        as(token(createOperatorHTTP("dead-letters:read")))
                .get("/v1/dead-letter/" + letter.id()).then().statusCode(200);
    }

    @Test
    @DisplayName("sends all the letters of a queue again")
    void resendsAll() {
        DeadLetter letter = died("events", "role.updated");

        as(token(createOperatorHTTP("dead-letters:resend")))
                .post("/v1/dead-letter/resend?queue=events").then().statusCode(200)
                .body("data.resent", greaterThanOrEqualTo(1));

        assertThat(outbox.findOldest(Integer.MAX_VALUE, Set.of())).extracting(OutboxEvent::id).contains(letter.id());
    }

    @Test
    @DisplayName("throws a letter away, and the audit log says who did it")
    void discards() {
        DeadLetter letter = died("events", "user.updated");
        TokenResponse operator = createOperatorHTTP("dead-letters:discard", "audit:read");

        as(operator).delete("/v1/dead-letter/" + letter.id()).then().statusCode(200);

        as(operator).get("/v1/audit-log?event=dead-letter.discarded&subject=" + letter.id()).then().statusCode(200)
                .body("content", hasSize(1))
                .body("content[0].actorId", equalTo(operator.user().getId().toString()));
        as(operator).delete("/v1/dead-letter/" + letter.id()).then().statusCode(404);
    }
}
