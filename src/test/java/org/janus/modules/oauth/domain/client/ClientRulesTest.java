package org.janus.modules.oauth.domain.client;

import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.shared.domain.result.FieldError;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.oauth.OAuthClientSamples.mobileApp;
import static org.janus.modules.oauth.OAuthClientSamples.service;
import static org.janus.modules.oauth.OAuthClientSamples.webApp;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("ClientRules")
class ClientRulesTest {

    static Stream<Arguments> right() {
        return Stream.of(
                argumentSet("with a server", webApp()),
                argumentSet("with a server that is too old for PKCE", webApp().requiresPkce(false)),
                argumentSet("on a phone", mobileApp()),
                argumentSet("that acts for itself, also in Janus", service("users:read").audiences(List.of("janus"))),
                argumentSet("that does everything", webApp()
                        .grantTypes(Set.of(GrantType.values()))
                        .scopes(Set.of("openid", "offline_access", "invoices:read"))
                        .audiences(List.of("https://api.example.com"))
                        .postLogoutRedirectUris(Set.of("https://app.example.com/bye"))
                        .backchannelLogoutUri("http://billing:8080/logout")
                        .homePage("https://example.com")
                        .privacyPolicy("https://example.com/privacy")
                        .terms("https://example.com/terms")));
    }

    @ParameterizedTest
    @MethodSource("right")
    @DisplayName("let there be an application")
    void right(OAuthClientEntity.OAuthClientEntityBuilder<?, ?> client) {
        assertThat(ClientRules.problemsOf(client.build(), "janus")).isEmpty();
    }

    static Stream<Arguments> wrong() {
        return Stream.of(
                argumentSet("a public one that acts for itself",
                        mobileApp().grantTypes(Set.of(GrantType.AUTHORIZATION_CODE, GrantType.CLIENT_CREDENTIALS)),
                        "grantTypes"),
                argumentSet("a public one without PKCE", mobileApp().requiresPkce(false), "requiresPkce"),
                argumentSet("refresh tokens without a login",
                        service().grantTypes(Set.of(GrantType.CLIENT_CREDENTIALS, GrantType.REFRESH_TOKEN)), "grantTypes"),
                argumentSet("a login that returns to nowhere", webApp().redirectUris(Set.of()), "redirectUris"),
                argumentSet("one that knows about users who do not log in to it", service("users:read", "email"), "scopes"),
                argumentSet("one that goes on without the user, and has no refresh tokens", webApp()
                        .grantTypes(Set.of(GrantType.AUTHORIZATION_CODE)).scopes(Set.of("offline_access")), "scopes"),
                argumentSet("one that uses the API of Janus for its users",
                        webApp().audiences(List.of("https://api.example.com", "janus")), "audiences"),
                argumentSet("one that returns to a wrong address after the login",
                        webApp().redirectUris(Set.of("https://app.example.com/ok", "http://evil.example")), "redirectUris"),
                argumentSet("one that returns to a wrong address after the logout",
                        webApp().postLogoutRedirectUris(Set.of("http://evil.example")), "postLogoutRedirectUris"),
                argumentSet("one that nobody can tell about a logout",
                        webApp().backchannelLogoutUri("nowhere"), "backchannelLogoutUri"),
                argumentSet("a public one that hears about a logout from who should not read it",
                        mobileApp().backchannelLogoutUri("http://app.example.com/logout"), "backchannelLogoutUri"),
                argumentSet("a script in place of its site", webApp().homePage("javascript:alert(1)"), "homePage"),
                argumentSet("a script in place of its policy",
                        webApp().privacyPolicy("javascript:alert(1)"), "privacyPolicy"),
                argumentSet("a script in place of its terms", webApp().terms("javascript:alert(1)"), "terms"));
    }

    @ParameterizedTest
    @MethodSource("wrong")
    @DisplayName("do not let there be")
    void wrong(OAuthClientEntity.OAuthClientEntityBuilder<?, ?> client, String field) {
        assertThat(ClientRules.problemsOf(client.build(), "janus")).extracting(FieldError::field).containsExactly(field);
    }

    @Test
    @DisplayName("say which address is wrong, and why")
    void messages() {
        OAuthClientEntity client = webApp().redirectUris(Set.of("http://evil.example")).build();

        assertThat(ClientRules.problemsOf(client, "janus")).containsExactly(new FieldError("redirectUris",
                "http://evil.example must use https, except on the device of the user"));
    }
}
