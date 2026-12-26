package org.janus.modules.social.adapter.out.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.smallrye.config.EnvConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import org.janus.modules.social.domain.visit.ProviderRequest;
import org.janus.modules.social.port.out.SocialProvider;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.properties.SocialProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

@Tag("unit")
@DisplayName("ConfiguredProviders")
class ConfiguredProvidersTest {

    private static ConfiguredProviders providers(Map<String, String> settings) {
        return providers(settings, mock(ProviderHttp.class));
    }

    private static ConfiguredProviders providers(Map<String, String> settings, ProviderHttp http) {
        Map<String, String> properties = new HashMap<>();
        settings.forEach((name, value) -> properties.put("janus.social." + name, value));
        return new ConfiguredProviders(
                ConfigMappings.of(SocialProperties.class, properties),
                http, new JsonCodec(new ObjectMapper()), new TestClock());
    }

    @Test
    @DisplayName("has none when nobody configured one, also when the variables are there and empty")
    void none() {
        assertThat(providers(Map.of()).all()).isEmpty();
        assertThat(providers(Map.of("google.client-id", "", "google.client-secret", "")).all()).isEmpty();
    }

    @Test
    @DisplayName("has the ones that are configured, by their id")
    void some() {
        ConfiguredProviders providers = providers(Map.of(
                "google.client-id", "janus", "google.client-secret", "secret",
                "oidc.acme.name", "Acme", "oidc.acme.issuer", "https://login.acme.com",
                "oidc.acme.client-id", "janus", "oidc.acme.client-secret", "secret"));

        assertThat(providers.all()).extracting(SocialProvider::id, SocialProvider::name)
                .containsExactly(tuple("google", "Google"), tuple("acme", "Acme"));
        assertThat(providers.find("google")).hasValueSatisfying(
                google -> assertThat(google).isInstanceOf(OidcProvider.class));
        assertThat(providers.find("github")).isEmpty();
    }

    /**
     * @return where people log in, when the page for it of an OpenID provider is where its metadata are
     */
    private static URI loginAddress(String id, Map<String, String> settings) {
        ProviderHttp http = mock();
        lenient().when(http.ask(any(), any())).then(call -> {
            String page = call.<HttpRequest>getArgument(1).uri().toString();
            return Map.of("issuer", page.replace("/.well-known/openid-configuration", ""),
                    "authorization_endpoint", page);
        });
        return providers(settings, http).find(id).orElseThrow().loginAddress(
                new ProviderRequest("state", "nonce", "verifier", "https://id.example.org/callback"));
    }

    static Stream<Arguments> loginPages() {
        return Stream.of(
                argumentSet("Google", "google",
                        Map.of("google.client-id", "janus", "google.client-secret", "secret"),
                        "https://accounts.google.com/.well-known/openid-configuration?",
                        List.of("scope=openid+email+profile", "prompt=select_account", "code_challenge_method=S256")),
                argumentSet("Microsoft", "microsoft",
                        Map.of("microsoft.client-id", "janus", "microsoft.client-secret", "secret"),
                        "https://login.microsoftonline.com/common/v2.0/.well-known/openid-configuration?",
                        List.of("scope=openid+email+profile", "prompt=select_account", "code_challenge_method=S256")),
                argumentSet("LinkedIn", "linkedin",
                        Map.of("linkedin.client-id", "janus", "linkedin.client-secret", "secret"),
                        "https://www.linkedin.com/oauth/.well-known/openid-configuration?",
                        List.of("scope=openid+email+profile")),
                argumentSet("GitLab", "gitlab",
                        Map.of("gitlab.client-id", "janus", "gitlab.client-secret", "secret"),
                        "https://gitlab.com/.well-known/openid-configuration?",
                        List.of("scope=openid+email+profile", "code_challenge_method=S256")),
                argumentSet("the GitLab of a company", "gitlab",
                        Map.of("gitlab.client-id", "janus", "gitlab.client-secret", "secret",
                                "gitlab.address", "https://git.example.com"),
                        "https://git.example.com/.well-known/openid-configuration?", List.of("response_type=code")),
                argumentSet("Apple", "apple", apple(AppleKeys.file(AppleKeys.generate())),
                        "https://appleid.apple.com/.well-known/openid-configuration?",
                        List.of("scope=name+email", "response_mode=form_post", "nonce=nonce")),
                argumentSet("GitHub", "github",
                        Map.of("github.client-id", "janus", "github.client-secret", "secret"),
                        "https://github.com/login/oauth/authorize?",
                        List.of("scope=read%3Auser+user%3Aemail", "prompt=select_account",
                                "code_challenge_method=S256")),
                argumentSet("the GitHub of a company", "github",
                        Map.of("github.client-id", "janus", "github.client-secret", "secret",
                                "github.address", "https://git.example.com"),
                        "https://git.example.com/login/oauth/authorize?", List.of("response_type=code")),
                argumentSet("Discord", "discord",
                        Map.of("discord.client-id", "janus", "discord.client-secret", "secret"),
                        "https://discord.com/oauth2/authorize?",
                        List.of("scope=identify+email", "code_challenge_method=S256")),
                argumentSet("Facebook", "facebook",
                        Map.of("facebook.client-id", "janus", "facebook.client-secret", "secret"),
                        "https://www.facebook.com/v25.0/dialog/oauth?", List.of("scope=email%2Cpublic_profile")),
                argumentSet("X", "x", Map.of("x.client-id", "janus", "x.client-secret", "secret"),
                        "https://x.com/i/oauth2/authorize?",
                        List.of("scope=users.read+tweet.read+users.email", "code_challenge_method=S256")),
                argumentSet("the Microsoft of a company", "microsoft",
                        Map.of("microsoft.client-id", "janus", "microsoft.client-secret", "secret",
                                "microsoft.tenant", "contoso.com"),
                        "https://login.microsoftonline.com/contoso.com/v2.0/.well-known/openid-configuration?",
                        List.of("response_type=code")));
    }

    @ParameterizedTest
    @MethodSource("loginPages")
    @DisplayName("sends people to ")
    void loginPages(String id, Map<String, String> settings, String start, List<String> parameters) {
        assertThat(loginAddress(id, settings).toString())
                .startsWith(start)
                .contains(parameters)
                .contains("client_id=janus", "redirect_uri=https%3A%2F%2Fid.example.org%2Fcallback", "state=state");
    }

    @Test
    @DisplayName("takes another provider from variables of the environment")
    void fromTheEnvironment() {
        SocialProperties properties = new SmallRyeConfigBuilder()
                .withMapping(SocialProperties.class)
                .withSources(new EnvConfigSource(Map.of(
                        "JANUS_SOCIAL_OIDC_ACME_NAME", "Acme",
                        "JANUS_SOCIAL_OIDC_ACME_ISSUER", "https://login.acme.com",
                        "JANUS_SOCIAL_OIDC_ACME_CLIENT_ID", "janus",
                        "JANUS_SOCIAL_OIDC_ACME_CLIENT_SECRET", "secret"), 300))
                .build().getConfigMapping(SocialProperties.class);

        assertThat(new ConfiguredProviders(
                properties, mock(ProviderHttp.class), new JsonCodec(new ObjectMapper()), new TestClock()).all())
                .extracting(SocialProvider::id).containsExactly("acme");
    }

    private static Map<String, String> apple(String privateKey) {
        return Map.of("apple.client-id", "janus", "apple.team-id", "TEAM123456",
                "apple.key-id", "KEY1234567", "apple.private-key", privateKey);
    }

    static Stream<Arguments> mistakes() {
        return Stream.of(
                argumentSet("an Apple without all that it takes", Map.of("apple.client-id", "janus"),
                        "janus.social.apple needs a client-id, a team-id, a key-id and a private-key"),
                argumentSet("an Apple with something else as key", apple("secret"),
                        "janus.social.apple.private-key must be the text of the .p8 file"),
                argumentSet("an id without a secret", Map.of("google.client-id", "janus"),
                        "janus.social.google has a client-id and no client-secret"),
                argumentSet("a secret without an id", Map.of("google.client-secret", "secret"),
                        "janus.social.google has a client-secret and no client-id"),
                argumentSet("an address that anybody on the way can read", acme("issuer", "http://login.acme.com"),
                        "janus.social.oidc.acme.issuer must be an https address"),
                argumentSet("an address that is none", acme("issuer", "login acme com"),
                        "janus.social.oidc.acme.issuer must be an https address"),
                argumentSet("a name that does not fit in an address",
                        Map.of("oidc.\"a/b\".name", "Acme", "oidc.\"a/b\".issuer", "https://login.acme.com",
                                "oidc.\"a/b\".client-id", "janus", "oidc.\"a/b\".client-secret", "secret"),
                        "janus.social.oidc.a/b"),
                argumentSet("another one with the name of Google",
                        Map.of("oidc.google.name", "Acme", "oidc.google.issuer", "https://login.acme.com",
                                "oidc.google.client-id", "janus", "oidc.google.client-secret", "secret"),
                        "janus.social.oidc.google"));
    }

    private static Map<String, String> acme(String name, String value) {
        Map<String, String> settings = new HashMap<>(Map.of(
                "oidc.acme.name", "Acme", "oidc.acme.issuer", "https://login.acme.com",
                "oidc.acme.client-id", "janus", "oidc.acme.client-secret", "secret"));
        settings.put("oidc.acme." + name, value);
        return settings;
    }

    @ParameterizedTest
    @MethodSource("mistakes")
    @DisplayName("stops the start for ")
    void mistakes(Map<String, String> settings, String message) {
        assertThatIllegalStateException().isThrownBy(() -> providers(settings)).withMessageContaining(message);
    }

    @Test
    @DisplayName("lets a provider on this machine go without encryption")
    void thisMachine() {
        assertThat(providers(acme("issuer", "http://localhost:9999")).all()).hasSize(1);
    }
}
