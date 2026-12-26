package org.janus.modules.sso.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.identity.application.dto.user.UserDTO;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("The account page")
class AccountPageControllerTest extends BaseTest {

    private final Browser browser = new Browser();

    @Test
    @DisplayName("says who is logged in, and lets them log out")
    void loggedIn() {
        UserDTO user = createUserHTTP().user();
        browser.open("/login").submit(Map.of("email", user.getEmail(), "password", PASSWORD));

        browser.open(browser.next());

        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("Your account");
        assertThat(browser.text()).contains(user.getEmail()).contains(user.getFullName());
        assertThat(browser.submit().title()).isEqualTo("You are logged out");
    }

    @Test
    @DisplayName("asks who comes without a login to log in")
    void notLoggedIn() {
        browser.open("/account");

        assertThat(browser.status()).isEqualTo(303);
        assertThat(browser.answer().getHeader("Location")).isEqualTo("http://localhost:8081/login?continue=%2Faccount");
    }
}
