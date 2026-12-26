package org.janus.modules.sso.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.janus.support.StrictProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestProfile(StrictProfile.class)
@Tag("integration")
@DisplayName("The login page, when only who confirmed the e-mail may log in")
class VerifiedEmailLoginPageTest extends BaseTest {

    private final Browser browser = new Browser();

    @Test
    @DisplayName("says what is missing, and lets the user in after that")
    void newUser() {
        String email = "ana." + UUID.randomUUID() + "@example.org";
        Map<String, String> credentials = Map.of("email", email, "password", PASSWORD);

        browser.open("/register").submit(Map.of("fullName", "Ana", "email", email, "password", PASSWORD));

        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("Look at your mailbox");
        assertThat(browser.answer().getCookies()).isEmpty();

        browser.open("/login").submit(credentials);

        assertThat(browser.status()).isEqualTo(403);
        assertThat(browser.title()).isEqualTo("Confirm your e-mail");
        assertThat(browser.link("Send me another link")).isEqualTo("/confirm-email");
        assertThat(browser.answer().getCookies()).isEmpty();

        String token = tokenIn(lastMailTo(email, "Confirm your e-mail"));
        browser.open("/confirm-email?token=" + token).submit();
        assertThat(browser.title()).isEqualTo("E-mail confirmed");

        browser.open(browser.link("Log in")).submit(credentials);
        assertThat(browser.title()).isEqualTo("You are logged in");
    }
}
