package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.RelyingParty;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;

@QuarkusTest
@Tag("integration")
@DisplayName("/account/applications")
class ConnectedApplicationsPageControllerTest extends BaseTest {

    private static final String PAGE = "/account/applications";

    private RelyingParty shop;
    private Browser browser;
    private TokenResponse user;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        shop = new RelyingParty(register(OAuthClientSamples.webApp().name("Shop <b>")
                .homePage("https://app.example.com/home"))).logIn(user);
        browser = shop.getBrowser();
    }

    private void allow(String scopes) {
        browser.open(shop.loginPage(scopes, Map.of())).submit(Map.of("decision", "allow"));
    }

    @Test
    @DisplayName("shows what each application may have, and takes it away")
    void removes() {
        allow("openid email");

        browser.open(browser.open("/account").link("Applications"));
        assertThat(browser.title()).isEqualTo("Applications that use your account");
        assertThat(browser.text())
                .contains("Shop <b>")
                .contains("See your e-mail address")
                .contains("You allowed it on")
                .doesNotContain("See your name")
                .doesNotContain("Last used");
        assertThat(browser.link("Shop <b>")).isEqualTo("https://app.example.com/home");

        assertThat(browser.submit().status()).isEqualTo(303);
        assertThat(browser.follow().text()).contains("No application uses your account");
        assertThat(browser.open(shop.loginPage("openid", Map.of())).title()).contains("wants to use your account");
    }

    @Test
    @DisplayName("shows also an application that asked nobody")
    void trusted() {
        RelyingParty intranet = new RelyingParty(
                register(OAuthClientSamples.webApp().name("Intranet").isTrusted(true)));
        String callback = browser.open(intranet.loginPage("openid", Map.of())).goesTo();
        intranet.exchange(callback.replaceFirst(".*[?&]code=([^&]*).*", "$1")).statusCode(200);

        assertThat(browser.open(PAGE).text())
                .contains("Intranet")
                .contains("Last used on")
                .doesNotContain("You allowed it on");
    }

    @Test
    @DisplayName("is only for who is logged in")
    void loggedOut() {
        allow("openid");
        browser.open(PAGE);
        String id = browser.typed("id");

        Browser another = new Browser();
        assertThat(another.open(PAGE).goesTo()).endsWith("/login?continue=/account/applications");
        given().header("Sec-Fetch-Site", "same-origin").formParam("id", id).redirects().follow(false)
                .when().post(PAGE).then()
                .statusCode(303).header("Location", endsWith("/login?continue=/account/applications"));

        assertThat(browser.open(PAGE).text()).contains("Shop <b>");
    }

    @Test
    @DisplayName("shows the list again when the application is gone already")
    void twice() {
        allow("openid");
        String id = browser.open(PAGE).typed("id");
        as(user).when().delete("/v1/connected-application/" + id).then().statusCode(200);

        assertThat(browser.submit().status()).isEqualTo(303);
        assertThat(browser.follow().text()).contains("No application uses your account");
    }
}
