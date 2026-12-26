package org.janus.modules.identity.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@Tag("integration")
@DisplayName("Confirming an e-mail")
class EmailVerificationControllerTest extends BaseTest {

    private static final String PATH = "/v1/auth/email-verification";
    private static final String SUBJECT = "Confirm your e-mail";

    private static ValidatableResponse post(String path, Map<String, String> body) {
        return given()
                .contentType(ContentType.JSON)
                .header("X-Forwarded-For", anyAddress())
                .header("Idempotency-Key", UUID.randomUUID())
                .body(body)
                .when().post(path).then();
    }

    private static boolean isVerified(TokenResponse user) {
        return given().header("Authorization", "Bearer " + user.token())
                .when().get("/v1/user/me").then().statusCode(200).extract().path("data.isEmailVerified");
    }

    @Test
    @DisplayName("takes the link that goes to every new user, as many times as they open it")
    void confirms() {
        TokenResponse user = createUserHTTP();
        String token = tokenIn(lastMailTo(user.user().getEmail(), SUBJECT));
        assertThat(isVerified(user)).isFalse();

        for (int time = 0; time < 2; time++) {
            post(PATH + "/complete", Map.of("token", token))
                    .statusCode(200).body("message", equalTo("E-mail confirmed!"));
            assertThat(isVerified(user)).isTrue();
        }
    }

    @Test
    @DisplayName("can start again with another link, until the e-mail is confirmed")
    void anotherLink() {
        TokenResponse user = createUserHTTP();
        String email = user.user().getEmail();
        String first = tokenIn(lastMailTo(email, SUBJECT));

        post(PATH, Map.of("email", email)).statusCode(202);
        String second = await().atMost(Duration.ofSeconds(10))
                .until(() -> tokenIn(lastMailTo(email, SUBJECT)), token -> !token.equals(first));
        post(PATH + "/complete", Map.of("token", second)).statusCode(200);

        int mails = mailbox.getMailsSentTo(email).size();
        post(PATH, Map.of("email", email)).statusCode(202);
        lastMailTo(createUserHTTP().user().getEmail(), SUBJECT);
        assertThat(mailbox.getMailsSentTo(email)).hasSize(mails);
    }

    @Test
    @DisplayName("does not work with a link that is for something else")
    void linkForSomethingElse() {
        String email = createUserHTTP().user().getEmail();
        post("/v1/auth/password-reset", Map.of("email", email)).statusCode(202);

        post(PATH + "/complete", Map.of("token", tokenIn(lastMailTo(email, "Reset your password"))))
                .statusCode(400).body("code", equalTo("invalid_link"));
        post("/v1/auth/password-reset/complete",
                Map.of("token", tokenIn(lastMailTo(email, SUBJECT)), "password", "another horse battery staple"))
                .statusCode(400).body("code", equalTo("invalid_link"));
    }

    @Test
    @DisplayName("needs a token")
    void invalidRequest() {
        post(PATH + "/complete", Map.of("token", " ")).statusCode(400);
        post(PATH, Map.of("email", "not an e-mail")).statusCode(400);
    }
}
