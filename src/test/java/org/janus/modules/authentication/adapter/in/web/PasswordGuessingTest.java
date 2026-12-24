package org.janus.modules.authentication.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@DisplayName("Guessing passwords")
class PasswordGuessingTest extends BaseTest {

    private static final String PASSWORD = "12345678";

    private static String anyAddress() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return "10.%d.%d.%d".formatted(random.nextInt(256), random.nextInt(256), random.nextInt(256));
    }

    private static ValidatableResponse login(String address, String email, String password) {
        return given()
                .contentType(ContentType.JSON)
                .header("X-Forwarded-For", address)
                .body(new LoginUserDTO(email, password))
                .when().post("/v1/auth/login").then();
    }

    private static void guessWrong(int times, String email) {
        for (int i = 0; i < times; i++) {
            login(anyAddress(), email, "wrong password")
                    .statusCode(401)
                    .body("code", equalTo("invalid_credentials"))
                    .body("detail", equalTo("Invalid credentials"));
        }
    }

    private static void assertBlocked(ValidatableResponse response, int seconds) {
        response.statusCode(429)
                .body("code", equalTo("too_many_attempts"))
                .body("detail", equalTo("Too many failed attempts. Try again later"));
        assertThat(Integer.parseInt(response.extract().header("Retry-After"))).isBetween(seconds - 10, seconds);
    }

    @Test
    @DisplayName("of an account has to wait after five mistakes, wherever they come from")
    void account() {
        String email = createUserHTTP().user().getEmail();

        guessWrong(5, email);

        assertBlocked(login(anyAddress(), email, "wrong password"), 30);
        assertBlocked(login(anyAddress(), email.toUpperCase(Locale.ROOT), PASSWORD), 30);
    }

    @Test
    @DisplayName("does not tell which accounts exist")
    void unknownAccount() {
        String email = "nobody." + UUID.randomUUID() + "@example.com";

        guessWrong(5, email);

        assertBlocked(login(anyAddress(), email, "wrong password"), 30);
    }

    @Test
    @DisplayName("starts again after the right one")
    void success() {
        String email = createUserHTTP().user().getEmail();

        guessWrong(4, email);
        login(anyAddress(), email, PASSWORD).statusCode(200);
        guessWrong(4, email);

        login(anyAddress(), email, PASSWORD).statusCode(200);
    }

    @Test
    @DisplayName("from one address is over after twenty mistakes, whatever the account")
    void address() {
        String address = anyAddress();
        String email = createUserHTTP().user().getEmail();
        for (int i = 0; i < 19; i++) {
            login(address, "nobody." + UUID.randomUUID() + "@example.com", "wrong password").statusCode(401);
        }
        login(address, email, PASSWORD).statusCode(200);
        login(address, email, "wrong password").statusCode(401);

        assertBlocked(login(address, email, PASSWORD), 900);
        login(anyAddress(), email, PASSWORD).statusCode(200);
    }
}
