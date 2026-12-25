package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.ws.rs.core.Application;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("The page that asks whether an application may have what it wants")
class ConsentPageControllerTest extends BaseTest {

    private static final String CALLBACK = "https://app.example.com/callback";

    private final Browser browser = new Browser();
    private TokenResponse user;
    private Application shop;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        shop = register(OAuthClientSamples.webApp()
                .name("Shop <b>")
                .privacyPolicy("https://app.example.com/privacy")
                .scopes(Set.of("openid", "email", "profile", "users:read")));
        logIn(user);
    }

    private void logIn(TokenResponse somebody) {
        browser.open("/login?switch=true")
                .submit(Map.of("email", somebody.user().getEmail(), "password", PASSWORD));
    }

    private String request(String scope) {
        return "/oauth2/authorize?response_type=code&state=abc&code_challenge_method=S256&code_challenge="
                + SecretTokens.hash("a".repeat(43)) + "&client_id=" + shop.client().getClientId()
                + "&redirect_uri=" + URLEncoder.encode(CALLBACK, StandardCharsets.UTF_8) + "&scope=" + scope;
    }

    @Test
    @DisplayName("shows who wants what, and does not ask again after the user allows it")
    void allows() {
        browser.open(request("openid+email+users:read"));

        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("Shop <b> wants to use your account");
        assertThat(browser.text())
                .contains("See your e-mail address")
                .contains("You go back to app.example.com")
                .contains(user.user().getEmail())
                .doesNotContain("See your name");
        assertThat(browser.link("Privacy policy")).isEqualTo("https://app.example.com/privacy");
        browser.submit(Map.of("decision", "allow"));

        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.next()).startsWith(CALLBACK + "?code=").endsWith("&state=abc");
        assertThat(browser.open(request("openid")).goesTo()).contains("?code=");
        assertThat(browser.open(request("openid+profile")).text()).contains("See your name");
    }

    @Test
    @DisplayName("says what the permissions of the user are for")
    void permissions() {
        TokenResponse operator = createOperatorHTTP("users:read");
        logIn(operator);

        browser.open(request("openid+users:read"));

        assertThat(browser.text()).contains("View user information and user lists");
    }

    @Test
    @DisplayName("lets the user say no")
    void denies() {
        browser.open(request("openid")).submit(Map.of("decision", "deny"));

        assertThat(browser.next()).startsWith(CALLBACK + "?error=access_denied").contains("&state=abc");
        assertThat(browser.open(request("openid")).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("does not take an answer that says something twice for a mistake of Janus")
    void repeatedScope() {
        browser.open(request("openid"));

        browser.submit(Map.of("decision", "allow", "scope", "openid openid"));

        assertThat(browser.next()).startsWith(CALLBACK + "?code=");
    }

    @Test
    @DisplayName("lets somebody else log in, and asks them too")
    void anotherUser() {
        browser.open(request("openid"));
        TokenResponse another = createUserHTTP();

        Browser tab = browser.open(browser.link("Use another account"));
        tab.submit(Map.of("email", another.user().getEmail(), "password", PASSWORD));

        assertThat(browser.next()).isEqualTo(request("openid"));
        assertThat(browser.open(browser.next()).text()).contains(another.user().getEmail());
    }

    @Test
    @DisplayName("asks for the login when it ended in the meantime")
    void loggedOut() {
        browser.open(request("openid"));
        request().header("Authorization", "Bearer " + user.token()).when().post("/v1/auth/logout-all");

        browser.submit(Map.of("decision", "allow"));

        assertThat(browser.status()).isEqualTo(303);
        assertThat(browser.goesTo()).startsWith("http://localhost:8081/login?continue=");
    }
}
