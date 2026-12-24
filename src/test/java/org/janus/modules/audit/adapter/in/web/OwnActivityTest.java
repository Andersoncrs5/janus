package org.janus.modules.audit.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.application.dto.role.RoleDTO;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@DisplayName("The activity of a user")
class OwnActivityTest extends BaseTest {

    private static final String ACTIVITY = "/v1/audit-log/me";

    private static RequestSpecification as(TokenResponse user) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + user.token())
                .header("Idempotency-Key", UUID.randomUUID());
    }

    @Test
    @DisplayName("says what happened to the account, but not which operator did it")
    void account() {
        TokenResponse user = createUserHTTP();
        String stranger = anyAddress();
        given()
                .contentType(ContentType.JSON)
                .header("X-Forwarded-For", stranger)
                .header("User-Agent", "Firefox")
                .body(new LoginUserDTO(user.user().getEmail(), "not the password"))
                .when().post("/v1/auth/login").then().statusCode(401);
        TokenResponse operator = createOperatorHTTP("users:update");
        as(operator).body("{\"username\": \"" + generateRandomString() + "\"}")
                .when().patch("/v1/user/" + user.user().getId()).then().statusCode(200);
        as(user).queryParam("size", 1).when().get("/v1/user").then().statusCode(403);

        String activity = as(user).queryParam("size", 3).when().get(ACTIVITY).then().statusCode(200)
                .body("content.event", contains("request.refused", "user.updated", "login.refused"))
                .body("content.by", contains("YOU", "OPERATOR", "UNKNOWN"))
                .body("content.outcome", contains("REFUSED", "SUCCESS", "REFUSED"))
                .body("content.ipAddress", contains(equalTo("127.0.0.1"), nullValue(), equalTo(stranger)))
                .body("content.userAgent", contains(notNullValue(), nullValue(), equalTo("Firefox")))
                .body("content[2].data.reason", equalTo("invalid_credentials"))
                .body("next", notNullValue())
                .extract().asString();
        assertThat(activity).doesNotContain(operator.user().getId().toString());
    }

    @Test
    @DisplayName("says what the user did, and nothing about the others")
    void actions() {
        TokenResponse operator = createOperatorHTTP("roles:create");
        RoleDTO role = createRoleHTTTP(operator);
        createUserHTTP();

        as(operator).queryParam("event", "role.*").when().get(ACTIVITY).then().statusCode(200)
                .body("content.by", contains("YOU"))
                .body("content.data.roleId", contains(role.getId().toString()))
                .body("next", nullValue());
    }

    @Test
    @DisplayName("needs a login")
    void anonymous() {
        given().when().get(ACTIVITY).then().statusCode(401);
    }
}
