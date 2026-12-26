package org.janus.modules.sso.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.http.Cookie;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.identity.application.dto.user.UserDTO;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.janus.support.SoftwareAuthenticator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.net.Authenticator;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@Tag("integration")
@DisplayName("The page that asks again who the user is")
class ConfirmIdentityPageControllerTest extends BaseTest {

    private static final String COOKIE = "janus-session";
    private static final String PAGE = "/login/confirm?continue=%2Fconfirm-email%3Ftoken%3Dabc";
    private static final String DESTINATION = "/confirm-email?token=abc";

    private final Browser browser = new Browser();
    private TokenResponse user;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
    }

    private String logIn(Map<String, String> more) {
        Map<String, String> form = new HashMap<>(Map.of("email", user.user().getEmail(), "password", PASSWORD));
        form.putAll(more);
        return browser.open("/login").submit(form).answer().getCookie(COOKIE);
    }

    private static int statusOfAccount(String cookie) {
        return given().cookie(COOKIE, cookie).redirects().follow(false).when().get("/account").statusCode();
    }

    /**
     * @return the session of the browser, which is the last one of the user
     */
    private SessionEntity session() {
        OffsetDateTime now = OffsetDateTime.now();
        return sessionRepository.findActiveByUserId(user.user().getId(), now, now.minusDays(1)).getFirst();
    }

    @Test
    @DisplayName("records the new login, and gives the browser another cookie")
    void confirms() {
        String cookie = logIn(Map.of("stay", "yes"));
        OffsetDateTime anHourAgo = OffsetDateTime.now().minusHours(1);
        sessionRepository.authenticate(session().getId(),
                new Authentication(anHourAgo, Set.of(AuthenticationMethod.PASSWORD)));

        browser.open(PAGE);
        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("Confirm that it is you");
        assertThat(browser.text()).contains(user.user().getEmail());
        browser.submit(Map.of("password", PASSWORD));

        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.next()).isEqualTo(DESTINATION);
        Cookie renewed = browser.answer().getDetailedCookie(COOKIE);
        assertThat(renewed.hasMaxAge()).isTrue();
        assertThat(statusOfAccount(renewed.getValue())).isEqualTo(200);
        assertThat(statusOfAccount(cookie)).isEqualTo(303);
        assertThat(session().getAuthentication().at()).isAfter(anHourAgo.plusMinutes(59));
    }

    @Test
    @DisplayName("says that the password is wrong")
    void wrongPassword() {
        logIn(Map.of());

        browser.open(PAGE).submit(Map.of("password", "wrong password"));

        assertThat(browser.status()).isEqualTo(403);
        assertThat(browser.title()).isEqualTo("Confirm that it is you");
        assertThat(browser.text()).contains("The current password is wrong");
        assertThat(browser.answer().getCookies()).isEmpty();
        assertThat(browser.submit(Map.of("password", PASSWORD)).next()).isEqualTo(DESTINATION);
    }

    @Test
    @DisplayName("asks for a code too, but only who has a second factor")
    void secondFactor() {
        logIn(Map.of());
        assertThat(browser.open(PAGE).answer().asString()).doesNotContain("name=\"code\"");
        Authenticator app = addAuthenticatorHTTP(user);

        browser.open(PAGE).submit(Map.of("password", PASSWORD, "code", app.recoveryCodes().getFirst()));

        assertThat(browser.next()).isEqualTo(DESTINATION);
        assertThat(session().getAuthentication().methods())
                .containsExactlyInAnyOrder(AuthenticationMethod.PASSWORD, AuthenticationMethod.ONE_TIME_CODE);
    }

    @Test
    @DisplayName("takes a passkey of the user, and of nobody else")
    void passkey() {
        SoftwareAuthenticator phone = addPasskeyHTTP(user);
        SoftwareAuthenticator another = addPasskeyHTTP(createUserHTTP());
        String cookie = logIn(Map.of());
        Supplier<RequestSpecification> page = () -> given().contentType(ContentType.JSON).cookie(COOKIE, cookie);
        Supplier<Map<String, Object>> options = () ->
                page.get().when().post("/login/confirm/passkey/options").then().statusCode(200)
                        .body("data.allowCredentials.id", contains(phone.credentialId()))
                        .extract().path("data");

        page.get().body(another.get(options.get())).when().post("/login/confirm/passkey")
                .then().statusCode(403).body("code", equalTo("unknown_passkey"));
        String renewed = page.get().body(phone.get(options.get())).when().post("/login/confirm/passkey")
                .then().statusCode(204).extract().cookie(COOKIE);

        assertThat(statusOfAccount(renewed)).isEqualTo(200);
        assertThat(session().getAuthentication().methods()).containsExactly(AuthenticationMethod.PASSKEY);
    }

    @Test
    @DisplayName("offers a passkey only to who has one")
    void withoutPasskeys() {
        logIn(Map.of());
        assertThat(browser.open(PAGE).answer().asString()).doesNotContain("id=\"passkey\"", "<script>");

        addPasskeyHTTP(user);

        assertThat(browser.open(PAGE).answer().asString())
                .contains("data-options=\"/login/confirm/passkey/options\"")
                .contains("data-login=\"/login/confirm/passkey\"");
    }

    @Test
    @DisplayName("does not offer the password when it is not enough")
    void twoFactors() {
        String page = PAGE + "&factors=2";
        logIn(Map.of());
        assertThat(browser.open(page).answer().asString()).contains("name=\"password\"");

        addPasskeyHTTP(user);
        assertThat(browser.open(page).answer().asString()).contains("id=\"passkey\"")
                .doesNotContain("name=\"password\"");
        assertThat(browser.typed("continue")).isEqualTo(DESTINATION);

        addAuthenticatorHTTP(user);
        assertThat(browser.open(page).answer().asString())
                .contains("id=\"passkey\"", "name=\"password\"", "name=\"code\"");
    }

    @Test
    @DisplayName("sends who is not logged in to the login")
    void notLoggedIn() {
        String login = "http://localhost:8081/login?continue=%2Fconfirm-email%3Ftoken%3Dabc";

        assertThat(browser.open(PAGE).answer().getHeader("Location")).isEqualTo(login);
        given().redirects().follow(false).formParam("continue", DESTINATION).formParam("password", PASSWORD)
                .when().post("/login/confirm").then().statusCode(303).header("Location", login);
        given().contentType(ContentType.JSON).when().post("/login/confirm/passkey/options")
                .then().statusCode(401).body("detail", equalTo("Log in first"));
    }

    @Test
    @DisplayName("lets somebody else log in")
    void anotherUser() {
        logIn(Map.of());
        UserDTO another = createUserHTTP().user();

        browser.open(browser.open(PAGE).link("Use another account"));
        assertThat(browser.title()).isEqualTo("Log in");
        browser.submit(Map.of("email", another.getEmail(), "password", PASSWORD));

        assertThat(browser.next()).isEqualTo(DESTINATION);
        assertThat(browser.open("/account").text()).contains(another.getEmail());
    }
}
