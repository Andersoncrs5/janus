package org.janus.modules.identity.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("Resetting a password")
class PasswordResetControllerTest extends BaseTest {

    private static final String PATH = "/v1/auth/password-reset";
    private static final String ANOTHER = "another horse battery staple";

    private static ValidatableResponse ask(String address, String email) {
        return given()
                .contentType(ContentType.JSON)
                .header("X-Forwarded-For", address)
                .header("Idempotency-Key", UUID.randomUUID())
                .body(Map.of("email", email))
                .when().post(PATH).then();
    }

    private static ValidatableResponse complete(String token, String password) {
        return given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID())
                .body(Map.of("token", token, "password", password))
                .when().post(PATH + "/complete").then();
    }

    private static ValidatableResponse login(String email, String password) {
        return given()
                .contentType(ContentType.JSON)
                .header("X-Forwarded-For", anyAddress())
                .body(new LoginUserDTO(email, password))
                .when().post("/v1/auth/login").then();
    }

    private String linkFor(String email) {
        ask(anyAddress(), email.toUpperCase(Locale.ROOT)).statusCode(202);
        return tokenIn(lastMailTo(email, "Reset your password"));
    }

    @Test
    @DisplayName("takes a link that goes by e-mail, ends the sessions and works once")
    void resets() {
        TokenResponse user = createUserHTTP();
        String email = user.user().getEmail();
        String token = linkFor(email);

        complete(token, ANOTHER).statusCode(200).body("message", equalTo("Password changed!"));

        login(email, PASSWORD).statusCode(401);
        login(email, ANOTHER).statusCode(200).body("data.user.isEmailVerified", equalTo(true));
        given().header("Authorization", "Bearer " + user.token())
                .when().get("/v1/user/me").then().statusCode(401);
        complete(token, "yet another horse battery").statusCode(400).body("code", equalTo("invalid_link"));
    }

    @Test
    @DisplayName("lets the user try another password when the first one is weak")
    void weakPassword() {
        String email = createUserHTTP().user().getEmail();
        String token = linkFor(email);

        complete(token, "password1234").statusCode(400).body("code", equalTo("weak_password"));
        complete(token, PASSWORD).statusCode(400).body("code", equalTo("repeated_password"));
        complete(token, ANOTHER).statusCode(200);
    }

    @Test
    @DisplayName("lets the user in at once, even after many wrong guesses")
    void afterGuesses() {
        String email = createUserHTTP().user().getEmail();
        for (int i = 0; i < 5; i++) {
            login(email, "wrong password").statusCode(401);
        }
        login(email, PASSWORD).statusCode(429);

        complete(linkFor(email), ANOTHER).statusCode(200);

        login(email, ANOTHER).statusCode(200);
    }

    @Test
    @DisplayName("does not tell who has an account")
    void unknownEmail() {
        String unknown = "nobody." + UUID.randomUUID() + "@example.com";
        String known = createUserHTTP().user().getEmail();

        String answer = ask(anyAddress(), unknown).statusCode(202).extract().path("message");
        assertThat(ask(anyAddress(), known).statusCode(202).extract().<String>path("message")).isEqualTo(answer);

        lastMailTo(known, "Reset your password");
        assertThat(mailbox.getMailsSentTo(unknown)).isEmpty();
    }

    @Test
    @DisplayName("makes who asks too often wait")
    void tooOften() {
        String address = anyAddress();
        for (int i = 0; i < 20; i++) {
            ask(address, "nobody." + UUID.randomUUID() + "@example.com").statusCode(202);
        }

        ask(address, "nobody@example.com").statusCode(429)
                .header("Retry-After", notNullValue())
                .body("code", equalTo("too_many_attempts"));
    }

    @Test
    @DisplayName("sends at most five links in an hour to the same user")
    void notTooManyMails() {
        String email = createUserHTTP().user().getEmail();
        for (int i = 0; i < 7; i++) {
            ask(anyAddress(), email).statusCode(202);
        }
        await().atMost(Duration.ofSeconds(10)).until(() -> {
            sendEmails.execute();
            return resetsSentTo(email) == 5;
        });

        linkFor(createUserHTTP().user().getEmail());

        assertThat(resetsSentTo(email)).isEqualTo(5);
    }

    private long resetsSentTo(String email) {
        return mailbox.getMailsSentTo(email).stream()
                .filter(mail -> mail.getSubject().equals("Reset your password")).count();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"email\": \" \"}", "{\"email\": \"not an e-mail\"}"})
    @DisplayName("needs an e-mail")
    void invalidRequest(String body) {
        given().contentType(ContentType.JSON).header("Idempotency-Key", UUID.randomUUID()).body(body)
                .when().post(PATH).then().statusCode(400);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"token\": \"a\"}", "{\"password\": \"correct horse battery staple\"}"})
    @DisplayName("needs a token and a password")
    void invalidCompletion(String body) {
        given().contentType(ContentType.JSON).header("Idempotency-Key", UUID.randomUUID()).body(body)
                .when().post(PATH + "/complete").then().statusCode(400);
    }
}
