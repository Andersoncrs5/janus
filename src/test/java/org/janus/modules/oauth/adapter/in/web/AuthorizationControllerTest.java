package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import jakarta.ws.rs.core.Application;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.RelyingParty;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.net.Authenticator;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("Where the applications send their users to log in")
class AuthorizationControllerTest extends BaseTest {

    private static final String CALLBACK = "https://app.example.com/callback?from=janus";

    private final Browser browser = new Browser();

    private static String authorize(Application application, Map<String, String> changes) {
        Map<String, String> parameters = new LinkedHashMap<>(Map.of(
                "client_id", application.client().getClientId(),
                "redirect_uri", CALLBACK,
                "response_type", "code",
                "scope", "openid email",
                "state", "a b&c=d/é",
                "code_challenge", SecretTokens.hash("a".repeat(43)),
                "code_challenge_method", "S256"));
        parameters.putAll(changes);
        return "/oauth2/authorize?" + parameters.entrySet().stream()
                .map(parameter -> parameter.getKey() + "=" + URLEncoder.encode(
                        parameter.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    private static Map<String, String> answer(String location) {
        assertThat(location).startsWith(CALLBACK + "&");
        return Stream.of(location.substring(CALLBACK.length() + 1).split("&"))
                .map(parameter -> parameter.split("=", 2))
                .collect(Collectors.toMap(parts -> parts[0], parts -> URLDecoder.decode(
                        parts[1].replace("+", "%2B"), StandardCharsets.UTF_8)));
    }

    private Application shop(boolean trusted) {
        return register(OAuthClientSamples.webApp().redirectUris(Set.of(CALLBACK)).isTrusted(trusted));
    }

    private TokenResponse loggedIn() {
        TokenResponse user = createUserHTTP();
        browser.open("/login").submit(Map.of("email", user.user().getEmail(), "password", PASSWORD));
        return user;
    }

    /**
     * @return the page that Janus shows before it answers
     */
    private Browser openPage(String request) {
        assertThat(browser.open(request).status()).isEqualTo(303);
        return browser.follow();
    }

    private void assertGoesOn(String path) {
        browser.open(path);
        assertThat(browser.status()).isEqualTo(303);
        assertThat(answer(browser.goesTo())).containsKey("code");
    }

    @Nested
    @DisplayName("the applications")
    class Applications {

        @Test
        @DisplayName("ask for the login, and then get a code")
        void logsIn() {
            TokenResponse user = createUserHTTP();
            String request = authorize(shop(true), Map.of());

            browser.open(request);
            assertThat(browser.status()).isEqualTo(303);
            browser.follow();
            assertThat(browser.title()).isEqualTo("Log in");
            browser.submit(Map.of("email", user.user().getEmail(), "password", PASSWORD));
            assertThat(browser.next()).isEqualTo(request);
            browser.open(browser.next());

            assertThat(browser.status()).isEqualTo(303);
            assertThat(browser.answer().getHeader("Cache-Control")).isEqualTo("no-store");
            assertThat(answer(browser.goesTo()))
                    .containsOnlyKeys("code", "state", "iss")
                    .containsEntry("state", "a b&c=d/é")
                    .containsEntry("iss", "http://localhost:8081");
        }

        @Test
        @DisplayName("learn what is wrong with their requests")
        void wrongRequest() {
            browser.open(authorize(shop(true), Map.of("response_type", "token")));

            assertThat(browser.status()).isEqualTo(303);
            assertThat(answer(browser.goesTo()))
                    .containsEntry("error", "unsupported_response_type")
                    .containsEntry("state", "a b&c=d/é");
        }

        @Test
        @DisplayName("have to be registered, with the same address")
        void unknown() {
            browser.open(authorize(shop(true), Map.of("redirect_uri", "https://evil.example/callback")));

            assertThat(browser.status()).isEqualTo(400);
            assertThat(browser.title()).isEqualTo("That did not work");
            assertThat(browser.goesTo()).isNull();
            assertThat(browser.answer().asString()).doesNotContain("evil.example");
        }

        @Test
        @DisplayName("may do it with a form of another site")
        void form() {
            Application shop = shop(true);

            Response answer = given().redirects().follow(false)
                    .header("Origin", "https://app.example.com").header("Sec-Fetch-Site", "cross-site")
                    .formParam("client_id", shop.client().getClientId()).formParam("state", "a b&c")
                    .when().post("/oauth2/authorize");

            assertThat(answer.statusCode()).isEqualTo(303);
            assertThat(answer.getHeader("Location")).isIn(
                    "http://localhost:8081/oauth2/authorize?client_id=" + shop.client().getClientId() + "&state=a+b%26c",
                    "http://localhost:8081/oauth2/authorize?state=a+b%26c&client_id=" + shop.client().getClientId());
        }

        @Test
        @DisplayName("on a device get the code through a page, because a browser may not open an app by itself")
        void app() {
            Application app = register(OAuthClientSamples.mobileApp().isTrusted(true));
            TokenResponse user = createUserHTTP();
            browser.open("/login").submit(Map.of("email", user.user().getEmail(), "password", PASSWORD));

            browser.open(authorize(app, Map.of("redirect_uri", "com.example.app:/callback")));

            assertThat(browser.status()).isEqualTo(200);
            assertThat(browser.next()).startsWith("com.example.app:/callback?code=");
            assertThat(browser.link("Go on")).isEqualTo(browser.next());
        }

        @Test
        @DisplayName("may get the answer in a form, or in a part of the address that stays in the browser")
        void responseModes() {
            loggedIn();
            Application shop = shop(true);

            assertThat(browser.open(authorize(shop, Map.of("response_mode", "fragment"))).goesTo())
                    .startsWith(CALLBACK + "#code=");

            browser.open(authorize(shop, Map.of("response_mode", "form_post")));
            assertThat(browser.status()).isEqualTo(200);
            assertThat(browser.answer().asString()).contains("<form method=\"post\" action=\"" + CALLBACK + "\">");
            assertThat(browser.typed("code")).hasSize(43);
            assertThat(browser.typed("state")).isEqualTo("a b&c=d/é");
        }
    }

    @Nested
    @DisplayName("what the applications want of the login: they")
    class Login {

        @ParameterizedTest
        @CsvSource({"prompt, login", "max_age, 0"})
        @DisplayName("may want another login, which happens once")
        void anotherLogin(String parameter, String value) {
            loggedIn();
            String request = authorize(shop(true), Map.of(parameter, value));

            openPage(request);
            assertThat(browser.title()).isEqualTo("Confirm that it is you");
            browser.submit(Map.of("password", PASSWORD));

            assertGoesOn(browser.next());
            assertThat(openPage(request).title()).isEqualTo("Confirm that it is you");
        }

        @Test
        @DisplayName("do not make somebody log in twice who was not logged in")
        void loginOnce() {
            TokenResponse user = createUserHTTP();

            openPage(authorize(shop(true), Map.of("prompt", "login", "login_hint", user.user().getEmail())));
            assertThat(browser.title()).isEqualTo("Log in");
            assertThat(browser.typed("email")).isEqualTo(user.user().getEmail());
            browser.submit(Map.of("password", PASSWORD));

            assertGoesOn(browser.next());
        }

        @Test
        @DisplayName("may want to know only whether somebody is logged in")
        void silent() {
            String request = authorize(shop(true), Map.of("prompt", "none"));
            assertThat(answer(browser.open(request).goesTo()))
                    .containsEntry("error", "login_required");

            loggedIn();

            assertGoesOn(request);
        }

        @Test
        @DisplayName("may want the user to choose the account")
        void chooseAccount() {
            TokenResponse user = loggedIn();

            openPage(authorize(shop(true), Map.of("prompt", "select_account")));

            assertThat(browser.title()).isEqualTo("Choose an account");
            assertGoesOn(browser.link("Go on as " + user.user().getEmail()));
        }

        @Test
        @DisplayName("may have a new user")
        void newUser() {
            openPage(authorize(shop(true), Map.of("prompt", "create")));

            assertThat(browser.title()).isEqualTo("Create an account");
            browser.submit(Map.of(
                    "fullName", "Ana", "email", UUID.randomUUID() + "@example.org", "password", PASSWORD));
            assertGoesOn(browser.next());
        }

        @Test
        @DisplayName("appear by name on every page on the way to them")
        void name() {
            Application shop = shop(true);
            String goesOn = "You go on to " + shop.client().getName() + " after this";

            assertThat(openPage(authorize(shop, Map.of())).text()).contains(goesOn);
            assertThat(browser.open(browser.link("Create an account")).text()).contains(goesOn);
            loggedIn();
            assertThat(browser.text()).doesNotContain("You go on to");
            assertThat(openPage(authorize(shop, Map.of("prompt", "select_account"))).text()).contains(goesOn);
            assertThat(openPage(authorize(shop, Map.of("prompt", "login"))).text()).contains(goesOn);
        }

        @Test
        @DisplayName("may want two factors, and hear when the user has only one")
        void twoFactors() {
            TokenResponse user = loggedIn();
            Application shop = shop(true);
            String request = authorize(shop, Map.of("acr_values", "urn:janus:acr:2fa"));
            assertThat(answer(browser.open(request).goesTo()))
                    .containsEntry("error", "unmet_authentication_requirements");

            Authenticator app = addAuthenticatorHTTP(user);
            openPage(request);
            assertThat(browser.title()).isEqualTo("Confirm that it is you");
            browser.submit(Map.of("password", PASSWORD, "code", app.recoveryCodes().getFirst()));

            assertGoesOn(browser.next());
        }

        @Test
        @DisplayName("may say with an ID token which user they mean")
        void expectedUser() {
            TokenResponse ana = createUserHTTP();
            RelyingParty shop = new RelyingParty(register(OAuthClientSamples.webApp().isTrusted(true)
                    .redirectUris(Set.of(CALLBACK, "https://app.example.com/callback")))).logIn(ana);
            String again = shop.loginPage("openid", Map.of("redirect_uri", CALLBACK,
                    "id_token_hint", shop.tokens("openid").getString("id_token")));
            Browser browser = shop.getBrowser();
            assertThat(answer(browser.open(again).goesTo())).containsKey("code");
            TokenResponse bia = createUserHTTP();
            shop.logIn(bia);

            browser.open(again).follow();
            assertThat(browser.title()).isEqualTo("Log in");
            browser.submit(Map.of("email", bia.user().getEmail(), "password", PASSWORD));
            assertThat(answer(browser.open(browser.next()).goesTo())).containsEntry("error", "login_required");

            browser.open(again).follow().submit(Map.of("email", ana.user().getEmail(), "password", PASSWORD));
            assertThat(answer(browser.open(browser.next()).goesTo())).containsKey("code");
        }
    }
}
