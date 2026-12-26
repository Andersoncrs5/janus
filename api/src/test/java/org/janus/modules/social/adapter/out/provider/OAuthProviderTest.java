package org.janus.modules.social.adapter.out.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.Headers;
import org.janus.modules.social.SocialSamples;
import org.janus.modules.social.domain.profile.ProviderException;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.domain.visit.ProviderAnswer;
import org.janus.modules.social.domain.visit.ProviderRequest;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.support.FakeSite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.janus.modules.social.domain.profile.ProviderException.Kind.REFUSED;

@Tag("unit")
@DisplayName("OAuthProvider")
class OAuthProviderTest {

    private static final ProviderRequest REQUEST =
            new ProviderRequest("the state", "the nonce", "the verifier", "https://id.example.org/callback");
    private static final SocialProfile PROFILE = SocialSamples.profile();

    private final FakeSite site = new FakeSite();

    @AfterEach
    void stop() {
        site.close();
    }

    private OAuthProvider provider(UnaryOperator<OAuthSettings.OAuthSettingsBuilder> change) {
        OAuthSettings settings = change.apply(OAuthSettings.builder()
                .id("fake").name("Fake")
                .loginPage("https://fake.example.org/login")
                .tokenPage(site.address() + "/token")
                .clientId("janus").clientSecret("s3cret&")
                .scope("read:user user:email")).build();
        return new OAuthProvider(settings, new ProviderHttp(FakeSite.http(), new JsonCodec(new ObjectMapper())),
                token -> token.equals("the token") ? PROFILE : null);
    }

    private static ProviderAnswer code() {
        return new ProviderAnswer("the state", "the code", null, null);
    }

    @Test
    @DisplayName("sends people to the login page with what OAuth 2.0 wants")
    void loginAddress() {
        URI address = provider(settings -> settings.more(Map.of("prompt", "select_account"))).loginAddress(REQUEST);

        assertThat(address.toString()).startsWith("https://fake.example.org/login?response_type=code&");
        assertThat(new FakeSite.Received("GET", address, new Headers(), "").query()).isEqualTo(Map.of(
                "response_type", "code",
                "client_id", "janus",
                "redirect_uri", "https://id.example.org/callback",
                "scope", "read:user user:email",
                "state", "the state",
                "code_challenge", REQUEST.codeChallenge(),
                "code_challenge_method", "S256",
                "prompt", "select_account"));
    }

    @Test
    @DisplayName("changes the code for a token and asks with it who the person is")
    void profile() {
        site.answer("/token", 200, Map.of("access_token", "the token", "token_type", "bearer"));

        assertThat(provider(settings -> settings).profileOf(code(), REQUEST)).isEqualTo(PROFILE);

        FakeSite.Received request = site.received("/token").getFirst();
        assertThat(request.header("Accept")).isEqualTo("application/json");
        assertThat(request.header("Authorization")).isNull();
        assertThat(request.form()).isEqualTo(Map.of(
                "grant_type", "authorization_code",
                "code", "the code",
                "redirect_uri", "https://id.example.org/callback",
                "code_verifier", "the verifier",
                "client_id", "janus",
                "client_secret", "s3cret&"));
    }

    @Test
    @DisplayName("shows the secret in a header, or sends no challenge, where the provider wants that")
    void quirks() {
        site.answer("/token", 200, Map.of("access_token", "the token"));
        OAuthProvider provider =
                provider(settings -> settings.quirks(Set.of(Quirk.SECRET_IN_HEADER, Quirk.WITHOUT_PKCE)));

        assertThat(provider.loginAddress(REQUEST).toString()).doesNotContain("code_challenge");
        assertThat(provider.profileOf(code(), REQUEST)).isEqualTo(PROFILE);

        FakeSite.Received request = site.received("/token").getFirst();
        assertThat(request.header("Authorization")).isEqualTo("Basic "
                + Base64.getEncoder().encodeToString("janus:s3cret%26".getBytes(StandardCharsets.UTF_8)));
        assertThat(request.form()).doesNotContainKeys("client_secret", "code_verifier");
    }

    @Test
    @DisplayName("sees that there is no token, also when the provider says that all is well")
    void refused() {
        site.answer("/token", 200, Map.of("error", "bad_verification_code", "error_description", "secret"));

        assertThatThrownBy(() -> provider(settings -> settings).profileOf(code(), REQUEST))
                .isInstanceOfSatisfying(ProviderException.class, problem -> assertThat(problem)
                        .returns(REFUSED, ProviderException::getKind)
                        .hasMessage("There is no access token in the answer and bad_verification_code"));
    }
}
