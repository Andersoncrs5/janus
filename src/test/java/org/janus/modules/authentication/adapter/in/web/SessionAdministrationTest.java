package org.janus.modules.authentication.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.net.URL;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
@Tag("integration")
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

    private String sessionOf(TokenResponse somebody) {
        return as(operator).queryParam("userId", somebody.user().getId()).get(URL)
                .then().statusCode(200)
                .body("content", hasSize(1))
                .extract().path("content[0].id");
    }

    private static TokenResponse logInAgain(TokenResponse somebody) {
        return request().body(Map.of("email", somebody.user().getEmail(), "password", PASSWORD)).post("/v1/auth/login")
                .then().statusCode(200).extract().jsonPath().getObject("data", LoginResponse.class).tokens();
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
    @DisplayName("sees one session, also when it is over")
    void finds() {
        String session = sessionOf(user);

        as(operator).get(URL + "/" + session).then()
                .statusCode(200)
                .body("data.id", equalTo(session))
                .body("data.userId", equalTo(user.user().getId().toString()))
                .body("data.isRevoked", equalTo(false));

        as(operator).delete(URL + "/" + session).then().statusCode(200);
        as(operator).get(URL + "/" + session).then().statusCode(200).body("data.isRevoked", equalTo(true));
    }

    @Test
    @DisplayName("ends one session, with everything that it gave, and only once")
    void endsOne() {
        String session = sessionOf(user);
        TokenResponse elsewhere = logInAgain(user);

        as(operator).delete(URL + "/" + session).then().statusCode(200);

        assertThat(works(user)).isFalse();
        assertThat(works(elsewhere)).isTrue();
        request().body(Map.of("refreshToken", user.refreshToken())).post("/v1/auth/refresh").then().statusCode(401);
        as(operator).delete(URL + "/" + session).then().statusCode(404);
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
        as(operator).get(URL + "/" + UUID.randomUUID()).then().statusCode(404);
        as(operator).delete(URL + "/" + UUID.randomUUID()).then().statusCode(404);
    }
}
