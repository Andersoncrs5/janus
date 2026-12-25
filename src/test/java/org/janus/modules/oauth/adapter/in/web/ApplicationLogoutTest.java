package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.RelyingParty;
import org.janus.modules.oauth.domain.client.ClientUris;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@Tag("integration")
@DisplayName("Where the applications send their users to log out")
class ApplicationLogoutTest extends BaseTest {

    private static final String BYE = "https://app.example.com/bye";

    private TokenResponse user;
    private RelyingParty shop;
    private Browser browser;
    private JsonPath tokens;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        shop = new RelyingParty(register(OAuthClientSamples.webApp().name("Shop <b>").isTrusted(true)
                .postLogoutRedirectUris(Set.of(BYE)))).logIn(user);
        browser = shop.getBrowser();
        tokens = shop.tokens("openid");
    }

    private static String logout(Map<String, String> parameters) {
        return "/oauth2/logout?" + ClientUris.queryOf(parameters);
    }

    private void assertLoggedOut() {
        assertThat(browser.answer().getDetailedCookie("janus-session").getMaxAge()).isZero();
        assertThat(browser.open("/account").goesTo()).endsWith("/login?continue=%2Faccount");
        shop.refresh(tokens.getString("refresh_token")).statusCode(400).body("error", equalTo("invalid_grant"));
    }

    @Test
    @DisplayName("ends the login that the application shows, and takes the browser back")
    void withHint() {
        browser.open(logout(Map.of("id_token_hint", tokens.getString("id_token"),
                "post_logout_redirect_uri", BYE, "state", "a b&c")));

        assertThat(browser.status()).isEqualTo(303);
        assertThat(browser.goesTo()).isEqualTo(BYE + "?state=a%20b%26c");
        assertLoggedOut();
    }

    @Test
    @DisplayName("says that it is done when the application wants nobody back")
    void withoutAddress() {
        browser.open(logout(Map.of("id_token_hint", tokens.getString("id_token"))));

        assertThat(browser.status()).isEqualTo(303);
        assertThat(browser.follow().title()).isEqualTo("You are logged out");
        browser.open("/oauth2/logout");
        assertThat(browser.follow().title()).isEqualTo("You are logged out");
        assertThat(browser.open("/account").status()).isEqualTo(303);
    }

    @Test
    @DisplayName("asks the user when the application does not show the login")
    void asks() {
        String request = logout(Map.of(
                "client_id", shop.clientId(), "post_logout_redirect_uri", BYE, "state", "abc"));
        browser.open(request);

        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("Log out?");
        assertThat(browser.text()).contains("Shop <b> asks to log you out").contains(user.user().getEmail());
        assertThat(browser.link("Stay logged in")).isEqualTo(BYE + "?state=abc");
        assertThat(browser.open("/account").status()).isEqualTo(200);

        browser.open(request).submit();

        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.next()).isEqualTo(BYE + "?state=abc");
        assertLoggedOut();
    }

    @Test
    @DisplayName("lets the user log out even when the request is wrong, and says what is wrong to who looks for it")
    void wrongRequest() {
        browser.open(logout(Map.of("id_token_hint", tokens.getString("id_token"),
                "post_logout_redirect_uri", "https://evil.example/")));

        assertThat(browser.title()).isEqualTo("Log out?");
        assertThat(browser.text())
                .contains("post_logout_redirect_uri is not registered for the application")
                .doesNotContain("evil.example");
        assertThat(browser.link("Stay logged in")).isEqualTo("/account");

        browser.submit();

        assertThat(browser.status()).isEqualTo(303);
        assertLoggedOut();
        assertThat(browser.open("/logout").title()).isEqualTo("You are logged out");
    }

    @Test
    @DisplayName("takes a form of another site, which comes without the login of the browser")
    void form() {
        given().redirects().follow(false)
                .header("Origin", "https://app.example.com").header("Sec-Fetch-Site", "cross-site")
                .formParam("state", "a b").when().post("/oauth2/logout").then()
                .statusCode(303).header("Location", "http://localhost:8081/oauth2/logout?state=a+b");
    }
}
