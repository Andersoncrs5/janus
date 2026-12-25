package org.janus.modules.sso.adapter.in.web;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
import org.janus.modules.social.port.out.SocialProvider;
import org.janus.modules.social.port.out.SocialProviders;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.janus.support.FakeIdentityProvider;
import org.janus.support.ProviderSamples;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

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
@DisplayName("The page of the logins at other systems")
class SocialLoginsPageControllerTest extends BaseTest {

    private static final String PAGE = "/account/logins";
    private static final String ADD = "form[action='/account/logins/fake']";
    private static final String REMOVE = "form[action='/account/logins']";

    @InjectMock
    SocialProviders providers;

    @Inject
    IManageSocialLoginsUseCase socialLogins;

    private final FakeIdentityProvider fake = new FakeIdentityProvider(Clock.systemUTC());
    private final Browser browser = new Browser();
    private TokenResponse user;

    @BeforeEach
    void setUp() {
        fake.getClaims().put("sub", UUID.randomUUID().toString());
        SocialProvider provider = ProviderSamples.provider(ProviderSamples.settings(fake).build(), Clock.systemUTC());
        when(providers.all()).thenReturn(List.of(provider));
        when(providers.find(any())).thenCallRealMethod();
        user = createUserHTTP();
        logIn(browser, user);
    }

    @AfterEach
    void stop() {
        fake.close();
    }

    private static void logIn(Browser browser, TokenResponse user) {
        browser.open("/login").submit(Map.of("email", user.user().getEmail(), "password", PASSWORD));
    }

    private Browser add() {
        browser.open(PAGE).submit(ADD, Map.of());
        assertThat(browser.status()).isEqualTo(200);
        return browser.open(fake.comeBack(browser.next()));
    }

    @Test
    @DisplayName("adds an account at a provider, whatever e-mail it has, and the user logs in with it from then on")
    void adds() {
        assertThat(browser.open("/account").link("Logins at other systems")).isEqualTo(PAGE);
        assertThat(browser.open(PAGE).text()).contains("You always log in here");

        add();

        assertThat(browser.goesTo()).isEqualTo("http://localhost:8081" + PAGE);
        assertThat(browser.follow().text()).contains("Fake", "ana@example.org", "Added on");
        assertThat(browser.answer().asString()).doesNotContain("Last used on");

        Browser another = new Browser().open("/login/with/fake");
        another.open(fake.comeBack(another.goesTo()));
        assertThat(another.open("/account").text()).contains(user.user().getEmail());
        assertThat(another.open(PAGE).text()).contains("Last used on");
    }

    @Test
    @DisplayName("removes one, and nobody logs in with it any more")
    void removes() {
        add().follow().submit(REMOVE, Map.of());

        assertThat(browser.status()).isEqualTo(303);
        assertThat(browser.follow().text()).doesNotContain("ana@example.org");
        assertThat(socialLogins.find(user.user().getId())).isEmpty();
    }

    @Test
    @DisplayName("removes nothing of another user")
    void removesOwn() {
        UUID another = createUserHTTP().user().getId();
        socialLogins.add(another, new SocialProfile("fake", "another " + another, null, false, "Bia"));

        add().follow().submit(REMOVE, Map.of("id", socialLogins.find(another).getFirst().getId().toString()));

        assertThat(browser.status()).isEqualTo(404);
        assertThat(socialLogins.find(another)).hasSize(1);
    }

    @Test
    @DisplayName("wants a recent login for both, and brings the user back after it")
    void recentLogin() {
        add().follow();
        loggedInAnHourAgo(user);
        String confirm = "http://localhost:8081/login/confirm?continue=%2Faccount%2Flogins";

        assertThat(browser.open(PAGE).submit(ADD, Map.of()).goesTo()).isEqualTo(confirm);
        assertThat(browser.open(PAGE).submit(REMOVE, Map.of()).goesTo()).isEqualTo(confirm);
        assertThat(socialLogins.find(user.user().getId())).hasSize(1);

        assertThat(browser.follow().submit(Map.of("password", PASSWORD)).next()).isEqualTo(PAGE);
        assertThat(browser.open(PAGE).submit(REMOVE, Map.of()).goesTo()).endsWith(PAGE);
        assertThat(socialLogins.find(user.user().getId())).isEmpty();
    }

    @Test
    @DisplayName("does not add an account with which another user logs in")
    void taken() {
        String subject = (String) fake.getClaims().get("sub");
        socialLogins.add(createUserHTTP().user().getId(), new SocialProfile("fake", subject, null, false, "Bia"));

        assertThat(add().status()).isEqualTo(409);

        assertThat(browser.text()).contains("Another user logs in with this account");
        assertThat(browser.link("Back to your logins")).isEqualTo(PAGE);
        assertThat(socialLogins.find(user.user().getId())).isEmpty();
    }

    @Test
    @DisplayName("adds nothing to somebody else who logged in meanwhile")
    void anotherUser() {
        TokenResponse another = createUserHTTP();
        String there = browser.open(PAGE).submit(ADD, Map.of()).next();
        browser.open("/login?switch=true").submit(Map.of("email", another.user().getEmail(), "password", PASSWORD));

        browser.open(fake.comeBack(there));

        assertThat(browser.status()).isEqualTo(403);
        assertThat(socialLogins.find(another.user().getId())).isEmpty();
        assertThat(socialLogins.find(user.user().getId())).isEmpty();
    }

    @Test
    @DisplayName("still shows a login of a provider that is off, and is not in the account page when all of them are")
    void providerOff() {
        add();
        when(providers.all()).thenReturn(List.of());

        assertThat(browser.open(PAGE).text()).contains("fake", "ana@example.org").doesNotContain("Add Fake");
        assertThat(browser.open("/account").text()).doesNotContain("Logins at other systems");
    }

    @Test
    @DisplayName("asks who comes without a login to log in")
    void notLoggedIn() {
        String login = "http://localhost:8081/login?continue=%2Faccount%2Flogins";
        assertThat(new Browser().open(PAGE).goesTo()).isEqualTo(login);
        given().redirects().follow(false).when().post(PAGE + "/fake").then().statusCode(303).header("Location", login);
        given().redirects().follow(false).formParam("id", UUID.randomUUID())
                .when().post(PAGE).then().statusCode(303).header("Location", login);
    }
}
