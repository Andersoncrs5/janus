package org.janus.modules.sso.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("The pages for who forgot the password")
class PasswordPageControllerTest extends BaseTest {

    private static final String SUBJECT = "Reset your password";
    private static final String ANOTHER = "another horse battery staple";

    private final Browser browser = new Browser();

    private String linkFor(String email) {
        browser.open("/forgot-password").submit(Map.of("email", email));
        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("Look at your mailbox");
        return "/reset-password?token=" + tokenIn(lastMailTo(email, SUBJECT));
    }

    @Test
    @DisplayName("send a link that lets the user choose another password")
    void resets() {
        String email = createUserHTTP().user().getEmail();
        String link = linkFor(email);
        assertThat(lastMailTo(email, SUBJECT).getText()).contains("http://localhost:8081" + link);

        browser.open(link).submit(Map.of("password", ANOTHER));

        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("Password changed");
        request().body(new LoginUserDTO(email, ANOTHER)).when().post("/v1/auth/login").then().statusCode(200);
    }

    @Test
    @DisplayName("say what is wrong with a password, and let the user try another one")
    void weakPassword() {
        browser.open(linkFor(createUserHTTP().user().getEmail()));

        browser.submit(Map.of("password", "password1234"));
        assertThat(browser.status()).isEqualTo(400);
        assertThat(browser.title()).isEqualTo("Choose a new password");
        assertThat(browser.text()).contains("The password is easy to guess.").doesNotContain("password1234");

        browser.submit(Map.of("password", PASSWORD));
        assertThat(browser.text()).contains("The password must not be one of your last passwords");

        assertThat(browser.submit(Map.of("password", ANOTHER)).title()).isEqualTo("Password changed");
    }

    @Test
    @DisplayName("send another link to who has one that does not work anymore")
    void oldLink() {
        browser.open("/reset-password?token=old").submit(Map.of("password", ANOTHER));

        assertThat(browser.status()).isEqualTo(400);
        assertThat(browser.title()).isEqualTo("This link does not work");
        assertThat(browser.link("Ask for another link")).isEqualTo("/forgot-password");
    }

    @Test
    @DisplayName("ask for the e-mail of who comes without a link")
    void withoutToken() {
        browser.open("/reset-password");

        assertThat(browser.status()).isEqualTo(303);
        assertThat(browser.answer().getHeader("Location")).isEqualTo("http://localhost:8081/forgot-password");
    }

    @Test
    @DisplayName("do not tell who has an account")
    void unknownEmail() {
        String known = browser.open("/forgot-password")
                .submit(Map.of("email", createUserHTTP().user().getEmail())).text();
        String unknown = browser.open("/forgot-password")
                .submit(Map.of("email", "nobody." + UUID.randomUUID() + "@example.com")).text();

        assertThat(unknown).isEqualTo(known);
    }
}
