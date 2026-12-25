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
@DisplayName("The page to choose who goes on")
class AccountChoicePageControllerTest extends BaseTest {

    private static final String PAGE = "/login/account?continue=%2Fconfirm-email%3Ftoken%3Dabc";
    private static final String DESTINATION = "/confirm-email?token=abc";

    private final Browser browser = new Browser();

    @Test
    @DisplayName("offers to go on as who is logged in, or as somebody else")
    void chooses() {
        UserDTO user = createUserHTTP().user();
        browser.open("/login").submit(Map.of("email", user.getEmail(), "password", PASSWORD));

        browser.open(PAGE);

        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("Choose an account");
        assertThat(browser.link("Go on as " + user.getEmail())).isEqualTo(DESTINATION);
        browser.open(browser.link("Use another account"));
        assertThat(browser.title()).isEqualTo("Log in");
    }

    @Test
    @DisplayName("asks for the login when nobody is logged in")
    void notLoggedIn() {
        assertThat(browser.open(PAGE).answer().getHeader("Location"))
                .isEqualTo("http://localhost:8081/login?continue=%2Fconfirm-email%3Ftoken%3Dabc");
    }
}
