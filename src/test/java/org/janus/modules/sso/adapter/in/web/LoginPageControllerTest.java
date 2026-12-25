package org.janus.modules.sso.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.http.Cookie;
import io.restassured.response.Response;
import org.janus.modules.authentication.application.dto.auth.ChangePasswordDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.janus.support.SoftwareAuthenticator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.net.Authenticator;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@Tag("integration")
@DisplayName("The login page")
class LoginPageControllerTest extends BaseTest {

    private static final String COOKIE = "janus-session";
    private static final String DESTINATION = "/confirm-email?token=abc";
    private static final String LOGIN = "/login?continue=%2Fconfirm-email%3Ftoken%3Dabc";

    private final Browser browser = new Browser();
    private TokenResponse user;
    private String email;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        email = user.user().getEmail();
    }

    private Map<String, String> credentials() {
        return Map.of("email", email, "password", PASSWORD);
    }

    private void assertLoggedIn() {
        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("You are logged in");
        assertThat(browser.next()).isEqualTo(DESTINATION);
        assertThat(browser.link("Go on")).isEqualTo(DESTINATION);
        assertThat(browser.open("/account").text()).contains(email);
    }

    private static int statusOfAccount(String cookie) {
        return given().cookie(COOKIE, cookie).redirects().follow(false).when().get("/account").statusCode();
    }

    @Nested
    @DisplayName("with a password")
    class Password {

        @Test
        @DisplayName("lets the user in and goes on to where they were going")
        void logsIn() {
            browser.open(LOGIN);
            assertThat(browser.status()).isEqualTo(200);
            assertThat(browser.title()).isEqualTo("Log in");

            browser.submit(credentials());

            assertThat(browser.answer().getDetailedCookie(COOKIE))
                    .returns("/", Cookie::getPath)
                    .returns(true, Cookie::isHttpOnly)
                    .returns("Lax", Cookie::getSameSite)
                    .returns(false, Cookie::hasMaxAge);
            assertLoggedIn();
        }

        @Test
        @DisplayName("remembers for a month who asks to stay logged in")
        void staysLoggedIn() {
            browser.open("/login").submit(Map.of("email", email, "password", PASSWORD, "stay", "yes"));

            assertThat(browser.answer().getDetailedCookie(COOKIE).getMaxAge())
                    .isCloseTo(Duration.ofDays(30).toSeconds(), within(60L));
        }

        @Test
        @DisplayName("does not ask who is already logged in")
        void alreadyLoggedIn() {
            browser.open("/login").submit(credentials());

            browser.open(LOGIN);

            assertThat(browser.status()).isEqualTo(303);
            assertThat(browser.answer().getHeader("Location")).isEqualTo("http://localhost:8081" + DESTINATION);
        }

        @Test
        @DisplayName("gives the browser another cookie on each login, and the old one stops working")
        void newCookie() {
            String first = browser.open("/login").submit(credentials()).answer().getCookie(COOKIE);

            String second = given().cookie(COOKIE, first).formParams(credentials()).when().post("/login").getCookie(COOKIE);

            assertThat(second).isNotEqualTo(first);
            assertThat(statusOfAccount(second)).isEqualTo(200);
            assertThat(statusOfAccount(first)).isEqualTo(303);
        }

        @Test
        @DisplayName("takes the long addresses that the applications come from")
        void longDestination() {
            String destination = "/oauth2/authorize?state=" + "x".repeat(6_000);

            browser.open("/login?continue=" + URLEncoder.encode(destination, StandardCharsets.UTF_8))
                    .submit(credentials());

            assertThat(browser.next()).isEqualTo(destination);
        }

        @Test
        @DisplayName("already has the e-mail that the application knows, which the person may change")
        void loginHint() {
            browser.open("/login?login_hint=ana%2Bshop%40example.org%22%3E%3Cb%3E");

            assertThat(browser.status()).isEqualTo(200);
            assertThat(browser.typed("email")).isEqualTo("ana+shop@example.org\"><b>");

            assertThat(browser.open("/login?login_hint=" + "a".repeat(321)).typed("email")).isEmpty();
        }
    }

    @Nested
    @DisplayName("when something is wrong")
    class Mistakes {

        @Test
        @DisplayName("says that the login is wrong, and keeps what is worth keeping")
        void wrongPassword() {
            browser.open(LOGIN).submit(Map.of("email", email, "password", "wrong password", "stay", "yes"));

            assertThat(browser.status()).isEqualTo(401);
            assertThat(browser.title()).isEqualTo("Log in");
            assertThat(browser.text()).contains("Wrong e-mail or password");
            assertThat(browser.answer().asString()).contains(email).doesNotContain("wrong password");
            assertThat(browser.answer().getCookies()).isEmpty();

            browser.submit(Map.of("password", PASSWORD));

            assertThat(browser.answer().getDetailedCookie(COOKIE).hasMaxAge()).isTrue();
            assertLoggedIn();
        }

        @Test
        @DisplayName("shows what somebody typed as text and nothing else")
        void escapes() {
            browser.open("/login").submit(Map.of("email", "\"><script>alert(1)</script>", "password", PASSWORD));

            assertThat(browser.status()).isEqualTo(401);
            assertThat(browser.answer().asString()).doesNotContain("<script>alert");
        }

        @Test
        @DisplayName("makes who guesses wait")
        void guessing() {
            browser.open("/login");
            for (int i = 0; i < 5; i++) {
                browser.submit(Map.of("email", email, "password", "wrong password"));
                assertThat(browser.status()).isEqualTo(401);
            }

            browser.submit(credentials());

            assertThat(browser.status()).isEqualTo(429);
            assertThat(browser.text()).contains("Too many attempts");
        }

        @Test
        @DisplayName("does not let in an account that was deactivated")
        void inactiveAccount() {
            as(loginMasterHTTP()).when().post("/v1/user/" + user.user().getId() + "/deactivate").then().statusCode(200);

            browser.open("/login").submit(credentials());

            assertThat(browser.status()).isEqualTo(403);
            assertThat(browser.text()).contains("This account is not active");
        }
    }

    @Nested
    @DisplayName("with a second factor")
    class SecondFactor {

        @Test
        @DisplayName("asks for the code of who has a second factor, as many times as it takes")
        void secondFactor() {
            Authenticator app = addAuthenticatorHTTP(user);

            browser.open(LOGIN).submit(credentials());
            assertThat(browser.status()).isEqualTo(200);
            assertThat(browser.title()).isEqualTo("Enter your code");
            assertThat(browser.answer().getCookies()).isEmpty();

            browser.submit(Map.of("code", "123"));
            assertThat(browser.status()).isEqualTo(403);
            assertThat(browser.title()).isEqualTo("Enter your code");
            assertThat(browser.text()).contains("The code is wrong or was already used");

            browser.submit(Map.of("code", app.secret().codeAt(Instant.now().plusSeconds(30))));
            assertLoggedIn();
        }

        @Test
        @DisplayName("does not ask again on a device that the user trusts")
        void trusts() {
            Authenticator app = addAuthenticatorHTTP(user);

            browser.open(LOGIN).submit(credentials());
            assertThat(browser.text()).contains("Do not ask again in this browser for 30 days");
            browser.submit(Map.of("code", app.secret().codeAt(Instant.now().plusSeconds(30)), "trust", "yes"));
            Cookie device = browser.answer().getDetailedCookie("janus-device");
            assertThat(device)
                    .returns(true, Cookie::isHttpOnly)
                    .returns("Lax", Cookie::getSameSite)
                    .returns((long) Duration.ofDays(400).toSeconds(), Cookie::getMaxAge);
            assertLoggedIn();

            browser.forget(COOKIE).open(LOGIN).submit(credentials());

            assertThat(browser.answer().getCookie("janus-device")).isEqualTo(device.getValue());
            assertLoggedIn();
        }

        @Test
        @DisplayName("asks again on a device that the user does not trust")
        void doesNotTrust() {
            Authenticator app = addAuthenticatorHTTP(user);

            browser.open(LOGIN).submit(credentials()).submit(Map.of("code", app.secret().codeAt(Instant.now().plusSeconds(30))));
            assertLoggedIn();
            browser.forget(COOKIE).open(LOGIN).submit(credentials());

            assertThat(browser.title()).isEqualTo("Enter your code");
        }

        @Test
        @DisplayName("takes a recovery code instead of the one of the app")
        void recoveryCode() {
            Authenticator app = addAuthenticatorHTTP(user);

            browser.open(LOGIN).submit(credentials())
                    .submit("details form", Map.of("code", app.recoveryCodes().getFirst()));

            assertLoggedIn();
        }

        @Test
        @DisplayName("starts again when the code comes too late")
        void lateCode() {
            Authenticator app = addAuthenticatorHTTP(user);
            browser.open(LOGIN).submit(credentials());
            as(user).body(new ChangePasswordDTO(PASSWORD, "another horse battery staple", app.recoveryCodes().getFirst()))
                    .when().put("/v1/auth/password").then().statusCode(200);

            browser.submit(Map.of("code", app.recoveryCodes().get(1)));

            assertThat(browser.status()).isEqualTo(401);
            assertThat(browser.title()).isEqualTo("Log in");
            assertThat(browser.text()).contains("The login took too long or was already completed. Start again");

            browser.submit(Map.of("email", email, "password", "another horse battery staple"));
            browser.submit(Map.of("code", app.recoveryCodes().get(1)));
            assertLoggedIn();
        }
    }

    @Nested
    @DisplayName("with a passkey")
    class Passkey {

        private static Response sendPasskey(Map<String, Object> credential) {
            return given().contentType(ContentType.JSON).queryParam("stay", true).body(credential)
                    .when().post("/login/passkey");
        }

        private static Map<String, Object> passkeyOptions() {
            return given().contentType(ContentType.JSON).when().post("/v1/auth/passkey/options").path("data");
        }

        @Test
        @DisplayName("lets in who has a passkey, without a password")
        void passkey() {
            SoftwareAuthenticator phone = addPasskeyHTTP(user);
            assertThat(browser.open("/login").answer().asString())
                    .contains("data-options=\"/v1/auth/passkey/options\"")
                    .contains("data-login=\"/login/passkey\"");

            Response answer = sendPasskey(phone.get(passkeyOptions()));

            assertThat(answer.statusCode()).isEqualTo(204);
            assertThat(answer.getDetailedCookie(COOKIE).hasMaxAge()).isTrue();
            assertThat(statusOfAccount(answer.getCookie(COOKIE))).isEqualTo(200);
        }

        @Test
        @DisplayName("says why a passkey does not work")
        void wrongPasskey() {
            SoftwareAuthenticator phone = addPasskeyHTTP(user);
            Map<String, Object> credential = phone.get(passkeyOptions());
            sendPasskey(credential);

            Response again = sendPasskey(credential);

            again.then().statusCode(401).body("code", equalTo("invalid_challenge"));
            assertThat(again.getCookies()).isEmpty();
        }
    }
}
