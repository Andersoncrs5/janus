package org.janus.modules.sso.adapter.in.web;

import com.sun.net.httpserver.Headers;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.Cookie;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
import org.janus.modules.social.port.out.SocialProvider;
import org.janus.modules.social.port.out.SocialProviders;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.janus.support.FakeIdentityProvider;
import org.janus.support.FakeSite;
import org.janus.support.ProviderSamples;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.net.Authenticator;
import java.net.URI;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@QuarkusTest
@Tag("integration")
@DisplayName("The login at another system")
class ProviderLoginControllerTest extends BaseTest {

    private static final String SESSION = "janus-session";
    private static final String VISIT = "janus-visit";
    private static final String DESTINATION = "/confirm-email?token=abc";
    private static final String AND_GO_ON = "?continue=%2Fconfirm-email%3Ftoken%3Dabc";
    private static final String LEAVE = "/login/with/fake" + AND_GO_ON;

    @InjectMock
    SocialProviders providers;

    @Inject
    IManageSocialLoginsUseCase socialLogins;

    private final FakeIdentityProvider fake = new FakeIdentityProvider(Clock.systemUTC());
    private final Browser browser = new Browser();
    private final String subject = UUID.randomUUID().toString();
    private final String email = "ana.%s@example.org".formatted(UUID.randomUUID());

    @BeforeEach
    void setUp() {
        fake.getClaims().putAll(Map.of("sub", subject, "email", email));
        SocialProvider provider = ProviderSamples.provider(ProviderSamples.settings(fake).build(), Clock.systemUTC());
        when(providers.all()).thenReturn(List.of(provider));
        when(providers.find(any())).thenCallRealMethod();
    }

    @AfterEach
    void stop() {
        fake.close();
    }

    private Browser comeBack() {
        return browser.open(fake.comeBack(browser.goesTo()));
    }

    private String state() {
        return new FakeSite.Received("GET", URI.create(browser.goesTo()), new Headers(), "").query().get("state");
    }

    /**
     * @return a user who logs in with the account at the provider
     */
    private TokenResponse userOfProvider() {
        TokenResponse user = createUserHTTP();
        socialLogins.add(user.user().getId(), new SocialProfile("fake", subject, email, true, "Ana"));
        return user;
    }

    private void assertLoggedIn(String as) {
        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("You are logged in");
        assertThat(browser.next()).isEqualTo(DESTINATION);
        assertThat(browser.answer().getDetailedCookie(SESSION).hasMaxAge()).isFalse();
        assertThat(browser.open("/account").text()).contains(as);
    }

    @Nested
    @DisplayName("begins")
    class Visit {

        @Test
        @DisplayName("is offered where people log in and where they create an account")
        void offered() {
            assertThat(browser.open("/login" + AND_GO_ON).link("Continue with Fake")).isEqualTo(LEAVE);
            assertThat(browser.open("/register" + AND_GO_ON).link("Continue with Fake")).isEqualTo(LEAVE);

            when(providers.all()).thenReturn(List.of());
            assertThat(browser.open("/login").text()).doesNotContain("Continue with");
        }

        @Test
        @DisplayName("takes the person there, and keeps something in this browser to know it again")
        void leaves() {
            browser.open(LEAVE);

            assertThat(browser.status()).isEqualTo(303);
            assertThat(browser.goesTo()).startsWith(fake.issuer() + "/authorize?")
                    .contains("redirect_uri=http%3A%2F%2Flocalhost%3A8081%2Flogin%2Fwith%2Ffake%2Fcallback");
            assertThat(browser.answer().getDetailedCookie(VISIT))
                    .returns("/", Cookie::getPath)
                    .returns(true, Cookie::isHttpOnly)
                    .returns("Lax", Cookie::getSameSite)
                    .returns(true, Cookie::hasMaxAge);
        }

        @Test
        @DisplayName("is not there for a provider that is off")
        void unknown() {
            assertThat(browser.open("/login/with/google").status()).isEqualTo(404);
            assertThat(browser.open("/login/with/google/callback?code=a&state=b").status()).isEqualTo(404);
        }
    }

    @Nested
    @DisplayName("ends")
    class Return {

        @Test
        @DisplayName("lets in who has an account with that login, and goes on to where they were going")
        void logsIn() {
            TokenResponse user = userOfProvider();
            browser.open(LEAVE);

            comeBack();

            assertLoggedIn(user.user().getEmail());
        }

        @Test
        @DisplayName("creates an account for who is new, and knows it the next time")
        void registers() {
            browser.open(LEAVE);
            comeBack();
            assertLoggedIn("Ana Souza");
            assertThat(browser.text()).contains(email);

            fake.getClaims().put("email", "another.address@example.org");
            browser.open(LEAVE);
            comeBack();
            assertLoggedIn(email);
        }

        @Test
        @DisplayName("may go on in two tabs at once")
        void twoTabs() {
            userOfProvider();
            String first = fake.comeBack(browser.open(LEAVE).goesTo());
            browser.open(LEAVE);

            assertThat(comeBack().title()).isEqualTo("You are logged in");
            assertThat(browser.open(first).title()).isEqualTo("You are logged in");
        }

        @Test
        @DisplayName("still asks for the code of who has a second factor")
        void secondFactor() {
            TokenResponse user = userOfProvider();
            Authenticator app = addAuthenticatorHTTP(user);
            browser.open(LEAVE);

            assertThat(comeBack().title()).isEqualTo("Enter your code");
            assertThat(browser.answer().getCookies()).isEmpty();

            browser.submit(Map.of("code", app.recoveryCodes().getFirst()));
            assertLoggedIn(user.user().getEmail());
        }

        @Test
        @DisplayName("takes the form of a provider that sends one, though the browser brings no cookie with it")
        void form() {
            given().redirects().follow(false).header("Sec-Fetch-Site", "cross-site")
                    .formParams(Map.of("code", "a&b", "state", "s", "user", "{\"name\":{\"firstName\":\"Ana\"}}"))
                    .when().post("/login/with/fake/callback")
                    .then().statusCode(303)
                    .header("Location", "http://localhost:8081/login/with/fake/callback?code=a%26b&state=s"
                            + "&user=%7B%22name%22%3A%7B%22firstName%22%3A%22Ana%22%7D%7D");
        }
    }

    @Nested
    @DisplayName("lets nobody in")
    class Refusal {

        @Test
        @DisplayName("gives nobody an account that has the same e-mail")
        void accountExists() {
            TokenResponse user = createUserHTTP();
            fake.getClaims().put("email", user.user().getEmail());
            browser.open(LEAVE);

            assertThat(comeBack().status()).isEqualTo(409);
            assertThat(browser.text()).contains("There is an account with this e-mail already");
            assertThat(browser.answer().getCookies()).isEmpty();
            assertThat(browser.link("Log in")).isEqualTo("/login" + AND_GO_ON);
            assertThat(socialLogins.find(user.user().getId())).isEmpty();
        }

        @Test
        @DisplayName("lets who changed their mind log in with something else")
        void cancelled() {
            browser.open(LEAVE);

            browser.open("/login/with/fake/callback?error=access_denied&state=" + state());

            assertThat(browser.status()).isEqualTo(401);
            assertThat(browser.text()).contains("You did not let Fake say who you are");
            assertThat(browser.link("Log in")).isEqualTo("/login" + AND_GO_ON);
        }

        @Test
        @DisplayName("does not take an answer that began in another browser, or that somebody uses again")
        void anotherBrowser() {
            userOfProvider();
            browser.open(LEAVE);
            String back = fake.comeBack(browser.goesTo());

            assertThat(new Browser().open(back).status()).as("no cookie").isEqualTo(400);

            browser.open(LEAVE);
            String again = fake.comeBack(browser.goesTo());
            assertThat(new Browser().open(LEAVE).open(again).status()).as("cookie of another browser").isEqualTo(400);

            browser.open(LEAVE);
            String used = fake.comeBack(browser.goesTo());
            assertThat(browser.open(used).status()).isEqualTo(200);
            assertThat(browser.open(used).status()).as("used").isEqualTo(400);
            assertThat(browser.text()).contains("The login took too long, or began in another browser");
            assertThat(browser.link("Log in")).isEqualTo("/login");
        }

        @Test
        @DisplayName("says when the provider does not answer")
        void unavailable() {
            fake.getSite().answer("/.well-known/openid-configuration", 500, "{}");

            assertThat(browser.open(LEAVE).status()).isEqualTo(503);
            assertThat(browser.text()).contains("Fake does not answer now");
            assertThat(browser.link("Log in")).isEqualTo("/login" + AND_GO_ON);
        }
    }

    @Nested
    @DisplayName("proves who somebody is")
    class Confirmation {

        @Test
        @DisplayName("is how who has nothing else proves again who they are")
        void confirmsLogin() {
            browser.open(LEAVE);
            comeBack();

            browser.open("/login/confirm" + AND_GO_ON);
            assertThat(browser.answer().asString()).doesNotContain("name=\"password\"", "id=\"passkey\"");
            assertThat(browser.link("Continue with Fake")).isEqualTo(LEAVE);

            when(providers.all()).thenReturn(List.of());
            assertThat(browser.open("/login/confirm" + AND_GO_ON).link("Choose a password")).isEqualTo("/forgot-password");
        }

        @Test
        @DisplayName("does not take the place of the password of who has one")
        void confirmsWithPassword() {
            TokenResponse user = userOfProvider();
            browser.open("/login").submit(Map.of("email", user.user().getEmail(), "password", PASSWORD));

            browser.open("/login/confirm" + AND_GO_ON);

            assertThat(browser.answer().asString()).contains("name=\"password\"").doesNotContain("Continue with");
        }
    }
}
