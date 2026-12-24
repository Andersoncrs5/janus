package org.janus.modules.authentication.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URL;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
@DisplayName("Who administers sessions")
class SessionAdministrationTest extends BaseTest {

    private static final String URL = "/v1/session";

    private TokenResponse operator;
    private TokenResponse user;

    @BeforeEach
    void setUp() {
        operator = createOperatorHTTP("sessions:read", "sessions:revoke");
        user = createUserHTTP();
    }

    private static RequestSpecification as(TokenResponse caller) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + caller.token())
                .header("Idempotency-Key", UUID.randomUUID());
    }

    private String sessionOf(TokenResponse somebody) {
        return as(operator).queryParam("userId", somebody.user().getId()).get(URL)
                .then().statusCode(200)
                .body("content", hasSize(1))
                .extract().path("content[0].id");
    }

    private static boolean works(TokenResponse caller) {
        return as(caller).get("/v1/user/me").statusCode() == 200;
    }

    @Test
    @DisplayName("sees the sessions of anybody")
    void lists() {
        as(operator).queryParam("userId", user.user().getId()).get(URL).then()
                .statusCode(200)
                .body("totalElements", equalTo(1))
                .body("content[0].userId", equalTo(user.user().getId().toString()))
                .body("content[0].ipAddress", equalTo("127.0.0.1"))
                .body("content[0].isRevoked", equalTo(false))
                .body("content[0].lastUsedAt", notNullValue());
    }

    @Test
    @DisplayName("ends one session")
    void endsOne() {
        as(operator).delete(URL + "/" + sessionOf(user)).then().statusCode(200);

        assertThat(works(user)).isFalse();
    }

    @Test
    @DisplayName("ends every session of a user")
    void endsAll() {
        as(operator).delete(URL + "/user/" + user.user().getId()).then().statusCode(200).body("data", equalTo(1));

        assertThat(works(user)).isFalse();
    }

    @Test
    @DisplayName("does not reach somebody who can do more than them")
    void limits() {
        TokenResponse stronger = createOperatorHTTP("sessions:read", "users:delete");

        as(operator).delete(URL + "/" + sessionOf(stronger)).then().statusCode(403);
        as(operator).delete(URL + "/user/" + stronger.user().getId()).then().statusCode(403)
                .body("detail", equalTo("You cannot do this to a user who can do more than you: users:delete"));

        assertThat(works(stronger)).isTrue();
    }

    @Test
    @DisplayName("gets 404 for a session that does not exist")
    void unknown() {
        as(operator).delete(URL + "/" + UUID.randomUUID()).then().statusCode(404);
    }
}
