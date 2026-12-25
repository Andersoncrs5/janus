package org.janus.modules.sso.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;

@QuarkusTest
@Tag("integration")
@DisplayName("The logout page")
class LogoutPageControllerTest extends BaseTest {

    private final Browser browser = new Browser();

    @Test
    @DisplayName("ends the session of the user after they say so")
    void logsOut() {
        TokenResponse user = createUserHTTP();
        browser.open("/login").submit(Map.of("email", user.user().getEmail(), "password", PASSWORD));
        assertThat(sessionsOf(user)).isEqualTo(2);

        browser.open("/logout");
        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("Log out?");
        assertThat(sessionsOf(user)).isEqualTo(2);

        browser.submit();
        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("You are logged out");
        assertThat(browser.answer().getDetailedCookie("janus-session").getMaxAge()).isZero();
        assertThat(sessionsOf(user)).isEqualTo(1);
        assertThat(browser.open("/account").status()).isEqualTo(303);
    }

    private int sessionsOf(TokenResponse user) {
        return as(user).when().get("/v1/session/me").then().statusCode(200).extract().path("data.size()");
    }

    @Test
    @DisplayName("records that the user did it")
    void audited() {
        TokenResponse user = createUserHTTP();
        browser.open("/login").submit(Map.of("email", user.user().getEmail(), "password", PASSWORD));

        browser.open("/logout").submit();

        as(user).queryParam("event", "session.ended").when().get("/v1/audit-log/me").then().statusCode(200)
                .body("content.by", contains("YOU"));
    }

    @Test
    @DisplayName("has nothing to ask who is not logged in")
    void notLoggedIn() {
        browser.open("/logout");

        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("You are logged out");
        assertThat(browser.link("Log in")).isEqualTo("/login");
    }
}
