package org.janus.modules.authentication.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

@QuarkusTest
@DisplayName("/v1/session")
class SessionControllerTest extends BaseTest {

    private static final String MINE = "/v1/session/me";

    private static RequestSpecification as(String token) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", UUID.randomUUID());
    }

    private static String loginFrom(String device, TokenResponse user) {
        return given()
                .contentType(ContentType.JSON)
                .header("User-Agent", device)
                .body(new LoginUserDTO(user.user().getEmail(), PASSWORD))
                .when().post("/v1/auth/login")
                .then().statusCode(200)
                .extract().path("data.token");
    }

    private static String idOf(String token) {
        return as(token).get(MINE).then().statusCode(200).extract().path("data.find { it.current }.id");
    }

    private static boolean works(String token) {
        return as(token).get("/v1/user/me").statusCode() == 200;
    }

    @Test
    @DisplayName("GET /me shows where the user is logged in, the last place used first")
    void lists() {
        TokenResponse user = createUserHTTP();
        loginFrom("phone", user);
        String laptop = loginFrom("laptop", user);

        as(laptop).get(MINE).then()
                .statusCode(200)
                .body("data.userAgent[0]", equalTo("laptop"))
                .body("data.userAgent[1]", equalTo("phone"))
                .body("data.current", contains(true, false, false))
                .body("data[0].ipAddress", equalTo("127.0.0.1"))
                .body("data[0].authenticationMethods", contains("pwd"))
                .body("data[0].keySet()", containsInAnyOrder(
                        "id", "ipAddress", "userAgent", "createdAt", "lastUsedAt", "expiresAt", "current",
                        "authenticationMethods"));
    }

    @Test
    @DisplayName("DELETE /me/{id} ends one session")
    void endsOne() {
        TokenResponse user = createUserHTTP();
        String phone = loginFrom("phone", user);

        as(user.token()).delete(MINE + "/" + idOf(phone)).then().statusCode(200);

        assertThat(works(phone)).isFalse();
        assertThat(works(user.token())).isTrue();
        as(user.token()).get(MINE).then().body("data", hasSize(1));
    }

    @Test
    @DisplayName("DELETE /me/{id} does not reach the sessions of somebody else")
    void sessionOfAnotherUser() {
        String somebody = createUserHTTP().token();

        as(createUserHTTP().token()).delete(MINE + "/" + idOf(somebody)).then().statusCode(404);

        assertThat(works(somebody)).isTrue();
    }

    @Test
    @DisplayName("DELETE /me ends the other sessions")
    void endsOthers() {
        TokenResponse user = createUserHTTP();
        String phone = loginFrom("phone", user);
        String laptop = loginFrom("laptop", user);

        as(laptop).delete(MINE).then().statusCode(200).body("data", equalTo(2));

        assertThat(works(laptop)).isTrue();
        assertThat(works(phone)).isFalse();
        assertThat(works(user.token())).isFalse();
    }

    @Test
    @DisplayName("POST /v1/auth/logout ends the current session and its refresh token")
    void logout() {
        TokenResponse user = createUserHTTP();
        String phone = loginFrom("phone", user);

        as(user.token()).post("/v1/auth/logout").then().statusCode(200);

        assertThat(works(user.token())).isFalse();
        assertThat(works(phone)).isTrue();
        given().contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID())
                .body(Map.of("refreshToken", user.refreshToken()))
                .when().post("/v1/auth/refresh").then().statusCode(401);
    }

    @Test
    @DisplayName("POST /v1/auth/logout-all ends every session")
    void logoutAll() {
        TokenResponse user = createUserHTTP();
        String phone = loginFrom("phone", user);

        as(user.token()).post("/v1/auth/logout-all").then().statusCode(200);

        assertThat(works(user.token())).isFalse();
        assertThat(works(phone)).isFalse();
    }
}
