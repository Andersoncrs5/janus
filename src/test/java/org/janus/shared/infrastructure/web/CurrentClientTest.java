package org.janus.shared.infrastructure.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("The client of a request")
class CurrentClientTest extends BaseTest {

    private SessionEntity loginAs(Map<String, String> headers) {
        TokenResponse user = createUserHTTP();
        given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .headers(headers)
                .body(Map.of("email", user.user().getEmail(), "password", PASSWORD))
                .post("/v1/auth/login")
                .then().statusCode(200);
        OffsetDateTime now = OffsetDateTime.now();
        return sessionRepository.findActiveByUserId(user.user().getId(), now, now.minusMinutes(1)).getFirst();
    }

    @Test
    @DisplayName("is the address of the connection when nothing was forwarded")
    void connectionAddress() {
        assertThat(loginAs(Map.of()).getIpAddress()).isEqualTo("127.0.0.1");
    }

    @Test
    @DisplayName("is the address that a trusted proxy forwarded")
    void forwardedAddress() {
        SessionEntity session = loginAs(Map.of("X-Forwarded-For", "203.0.113.9", "User-Agent", "Firefox"));

        assertThat(session.getIpAddress()).isEqualTo("203.0.113.9");
        assertThat(session.getUserAgent()).isEqualTo("Firefox");
    }

    @Test
    @DisplayName("fits in its column however long the user agent is")
    void longUserAgent() {
        assertThat(loginAs(Map.of("User-Agent", "x".repeat(2000))).getUserAgent()).hasSize(512);
    }
}
