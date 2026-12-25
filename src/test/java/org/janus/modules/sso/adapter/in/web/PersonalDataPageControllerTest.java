package org.janus.modules.sso.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("The page of the personal data")
class PersonalDataPageControllerTest extends BaseTest {

    private static final String PAGE = "/account/data";
    private static final String COPY = "form[action='/account/data/copy']";
    private static final String ERASE = "form[action='/account/data/erase']";
    private static final Map<String, String> SURE = Map.of("sure", "yes");

    private final Browser browser = new Browser();
    private TokenResponse user;
    private UUID id;

    @BeforeEach
    void logIn() {
        user = createUserHTTP();
        id = user.user().getId();
        browser.open("/login").submit(Map.of("email", user.user().getEmail(), "password", PASSWORD));
    }

    @Test
    @DisplayName("gives a file with everything")
    void copies() {
        assertThat(browser.open("/account").link("Your data")).isEqualTo(PAGE);

        browser.open(PAGE).submit(COPY, Map.of());

        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.answer().getHeader("Content-Disposition"))
                .isEqualTo("attachment; filename=\"janus-data.json\"");
        assertThat(browser.answer().getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(browser.answer().jsonPath().getString("data.account[0].email")).isEqualTo(user.user().getEmail());
    }

    @Test
    @DisplayName("forgets who is sure, and the browser forgets them too")
    void erases() {
        browser.open(PAGE).submit(ERASE, Map.of());
        assertThat(browser.status()).isEqualTo(400);
        assertThat(browser.text()).contains("Say that you know that there is no way back");
        assertThat(userRepository.existsById(id)).isTrue();

        browser.submit(ERASE, SURE);

        assertThat(browser.title()).isEqualTo("You are forgotten");
        assertThat(userRepository.findByIdWithDeleted(id)).get()
                .returns("erased-" + id + "@erased.invalid", UserEntity::getEmail);
        assertThat(browser.open(PAGE).goesTo()).endsWith("/login?continue=%2Faccount%2Fdata");
    }

    @Test
    @DisplayName("wants a recent login for both, and brings the user back after it")
    void recentLogin() {
        loggedInAnHourAgo(user);
        String confirm = "http://localhost:8081/login/confirm?continue=%2Faccount%2Fdata";

        assertThat(browser.open(PAGE).submit(COPY, Map.of()).goesTo()).isEqualTo(confirm);
        assertThat(browser.open(PAGE).submit(ERASE, SURE).goesTo()).isEqualTo(confirm);
        assertThat(userRepository.existsById(id)).isTrue();

        assertThat(browser.follow().submit(Map.of("password", PASSWORD)).next()).isEqualTo(PAGE);
        assertThat(browser.open(PAGE).submit(COPY, Map.of()).status()).isEqualTo(200);
    }
}
