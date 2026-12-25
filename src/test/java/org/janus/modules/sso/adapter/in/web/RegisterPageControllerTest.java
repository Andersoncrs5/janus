package org.janus.modules.sso.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.mockito.InjectSpy;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;

@QuarkusTest
@Tag("integration")
@DisplayName("The page to create an account")
class RegisterPageControllerTest extends BaseTest {

    private static final String DESTINATION = "/confirm-email?token=abc";

    @InjectSpy
    IRegisterUseCase register;

    private final Browser browser = new Browser();
    private final String email = "ana." + UUID.randomUUID() + "@example.org";

    @Test
    @DisplayName("lets a new user in, and goes on to where they were going")
    void registers() {
        browser.open("/login?continue=%2Fconfirm-email%3Ftoken%3Dabc");

        browser.open(browser.link("Create an account"));
        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("Create an account");
        browser.submit(Map.of("fullName", "Ana Souza", "email", email, "password", PASSWORD));

        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("You are logged in");
        assertThat(browser.next()).isEqualTo(DESTINATION);
        assertThat(browser.answer().getDetailedCookie("janus-session").hasMaxAge()).isFalse();
        assertThat(browser.open("/account").text()).contains("Ana Souza").contains(email);
    }

    @Test
    @DisplayName("says what is wrong with the password, and keeps the rest")
    void weakPassword() {
        browser.open("/register").submit(Map.of("fullName", "Ana Souza", "email", email, "password", "ana souza 1234"));

        assertThat(browser.status()).isEqualTo(400);
        assertThat(browser.title()).isEqualTo("Create an account");
        assertThat(browser.text()).contains("The password is easy to guess. Your name and your e-mail do not count.");
        assertThat(browser.answer().asString()).contains("Ana Souza", email).doesNotContain("ana souza 1234");

        assertThat(browser.submit(Map.of("password", PASSWORD)).title()).isEqualTo("You are logged in");
    }

    @Test
    @DisplayName("does not take an e-mail that somebody uses")
    void repeatedEmail() {
        String used = createUserHTTP().user().getEmail();

        browser.open("/register").submit(Map.of("fullName", "Ana Souza", "email", used, "password", PASSWORD));

        assertThat(browser.status()).isEqualTo(409);
        assertThat(browser.text()).contains("Email already exists");
        assertThat(browser.answer().getCookies()).isEmpty();
    }

    @Test
    @DisplayName("is not there when only the operators create users")
    void closed() {
        doReturn(false).when(register).isOpen();

        assertThat(browser.open("/login").text()).doesNotContain("Create an account");
        assertThat(browser.open("/register").status()).isEqualTo(403);
        assertThat(browser.text()).contains("Registration is closed");
    }
}
