package org.janus.modules.social.adapter.out.provider;

import io.smallrye.config.EnvConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import org.janus.modules.social.port.out.SocialProvider;
import org.janus.shared.infrastructure.properties.SocialProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.mock;

@DisplayName("ConfiguredProviders")
class ConfiguredProvidersTest {

    private static ConfiguredProviders providers(Map<String, String> settings) {
        Map<String, String> properties = new HashMap<>();
        settings.forEach((name, value) -> properties.put("janus.social." + name, value));
        return new ConfiguredProviders(
                ConfigMappings.of(SocialProperties.class, properties), mock(ProviderHttp.class), new TestClock());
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

        assertThat(new ConfiguredProviders(properties, mock(ProviderHttp.class), new TestClock()).all())
                .extracting(SocialProvider::id).containsExactly("acme");
    }

    static Stream<Arguments> mistakes() {
        return Stream.of(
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
