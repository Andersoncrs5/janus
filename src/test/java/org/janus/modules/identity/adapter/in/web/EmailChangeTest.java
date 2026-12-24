package org.janus.modules.identity.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@DisplayName("Changing an e-mail")
class EmailChangeTest extends BaseTest {

    private static final String SUBJECT = "Confirm your new e-mail";

    private static String somebody() {
        return "new." + UUID.randomUUID() + "@example.org";
    }

    private static RequestSpecification asUser(TokenResponse user) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + user.token())
                .header("Idempotency-Key", UUID.randomUUID());
    }

    private static ValidatableResponse confirm(String token) {
        return given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID())
                .body(Map.of("token", token))
                .when().post("/v1/auth/email-verification/complete").then();
    }

    private static int login(String email) {
        return given()
                .contentType(ContentType.JSON)
                .header("X-Forwarded-For", anyAddress())
                .body(new LoginUserDTO(email, PASSWORD))
                .when().post("/v1/auth/login").statusCode();
    }

    @Test
    @DisplayName("waits until the user proves that the new one is theirs, and then tells the old one")
    void changes() {
        TokenResponse user = createUserHTTP();
        String old = user.user().getEmail();
        String email = somebody();

        asUser(user).body(Map.of("email", email)).when().put("/v1/user/email").then().statusCode(202);
        String token = tokenIn(lastMailTo(email, SUBJECT));
        assertThat(login(old)).isEqualTo(200);
        assertThat(login(email)).isEqualTo(401);

        confirm(token).statusCode(200);
        confirm(token).statusCode(200);

        assertThat(login(old)).isEqualTo(401);
        assertThat(login(email)).isEqualTo(200);
        asUser(user).when().get("/v1/user/me").then().statusCode(200)
                .body("data.email", equalTo(email))
                .body("data.isEmailVerified", equalTo(true));
        assertThat(lastMailTo(old, "The e-mail of your account changed").getText()).doesNotContain(email);
    }

    @Test
    @DisplayName("ends the links that went to the old address")
    void oldLinks() {
        TokenResponse user = createUserHTTP();
        String toTheOldOne = tokenIn(lastMailTo(user.user().getEmail(), "Confirm your e-mail"));
        String email = somebody();
        asUser(user).body(Map.of("email", email)).when().put("/v1/user/email").then().statusCode(202);
        confirm(tokenIn(lastMailTo(email, SUBJECT))).statusCode(200);

        confirm(toTheOldOne).statusCode(400).body("code", equalTo("invalid_link"));
    }

    @Test
    @DisplayName("does not happen when somebody else got the address in the meantime")
    void takenMeanwhile() {
        TokenResponse user = createUserHTTP();
        String email = somebody();
        asUser(user).body(Map.of("email", email)).when().put("/v1/user/email").then().statusCode(202);
        String token = tokenIn(lastMailTo(email, SUBJECT));
        UserEntity faster = createSampleUser();
        faster.setEmail(email);
        userRepository.insert(faster);

        confirm(token).statusCode(409).body("detail", equalTo("Email already exists"));

        assertThat(login(user.user().getEmail())).isEqualTo(200);
        asUser(user).body(Map.of("email", email)).when().put("/v1/user/email").then().statusCode(409);
    }

    @Test
    @DisplayName("can be started by an operator, for a user who can do no more than they")
    void byOperator() {
        TokenResponse operator = createOperatorHTTP("users:update");
        TokenResponse user = createUserHTTP();
        TokenResponse stronger = createOperatorHTTP("users:update", "users:delete");
        String email = somebody();

        asUser(operator).body(Map.of("email", email)).when().put("/v1/user/" + user.user().getId() + "/email")
                .then().statusCode(202);
        asUser(operator).body(Map.of("email", somebody())).when().put("/v1/user/" + stronger.user().getId() + "/email")
                .then().statusCode(403);

        confirm(tokenIn(lastMailTo(email, SUBJECT))).statusCode(200);
        assertThat(login(email)).isEqualTo(200);
    }

    @Test
    @DisplayName("needs a valid address")
    void invalid() {
        asUser(createUserHTTP()).body(Map.of("email", "not an e-mail")).when().put("/v1/user/email")
                .then().statusCode(400);
    }
}
