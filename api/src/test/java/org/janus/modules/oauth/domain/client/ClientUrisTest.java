package org.janus.modules.oauth.domain.client;

import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("ClientUris")
class ClientUrisTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "https://app.example.com/callback?from=janus",
            "http://localhost:3000/callback",
            "http://127.0.0.1/callback",
            "http://[::1]:8080/callback",
            "com.example.app:/callback",
            "com.example.app://callback"})
    @DisplayName("lets the browser return to")
    void redirect(String uri) {
        assertThat(ClientUris.problemOfRedirect(uri)).isEmpty();
    }

    static Stream<Arguments> refused() {
        return Stream.of(
                argumentSet("a part of a URI", "/callback", "must be a complete URI"),
                argumentSet("what is not a URI", "https://app.example.com/a b", "must be a complete URI"),
                argumentSet("a letter that browsers would write in another way", "https://app.example.com/ç",
                        "must be a complete URI"),
                argumentSet("a fragment", "https://app.example.com/#callback", "must not have a fragment"),
                argumentSet("a user", "https://app.example.com@evil.example/", "must not have a user"),
                argumentSet("no host", "https:///callback", "must have a host"),
                argumentSet("any host", "https://*.example.com/callback", "must have a host"),
                argumentSet("a page that anybody on the way could read", "http://app.example.com/callback",
                        "must use https, except on the device of the user"),
                argumentSet("a scheme that any app could have", "myapp://callback",
                        "must have a scheme that no other application has, such as com.example.app"),
                argumentSet("a script", "javascript:alert(1)",
                        "must have a scheme that no other application has, such as com.example.app"));
    }

    @ParameterizedTest
    @MethodSource("refused")
    @DisplayName("does not let the browser return to")
    void refusedRedirect(String uri, String problem) {
        assertThat(ClientUris.problemOfRedirect(uri)).contains(problem);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "none", value = {
            "https://example.com/privacy, none",
            "http://localhost:3000, none",
            "http://example.com, 'must use https, except on the device of the user'",
            "javascript:alert(1), 'must be the address of a page'",
            "com.example.app:/, 'must be the address of a page'"})
    @DisplayName("only links to pages")
    void page(String uri, String problem) {
        assertThat(ClientUris.problemOfPage(uri)).isEqualTo(Optional.ofNullable(problem));
    }

    @ParameterizedTest
    @CsvSource(nullValues = "none", value = {
            "https://app.example.com/logout, none",
            "http://billing:8080/logout, none",
            "http://user@billing:8080/logout, must not have a user",
            "com.example.app:/logout, must be the address of a page"})
    @DisplayName("tells servers, even the ones of an internal network, about a logout")
    void server(String uri, String problem) {
        assertThat(ClientUris.problemOfServer(uri)).isEqualTo(Optional.ofNullable(problem));
    }

    @ParameterizedTest
    @CsvSource({
            "CONFIDENTIAL, https://app.example.com/callback, true",
            "CONFIDENTIAL, https://app.example.com/callback/, false",
            "CONFIDENTIAL, https://app.example.com/callback?next=x, false",
            "CONFIDENTIAL, https://app.example.com:8443/callback, false",
            "CONFIDENTIAL, https://APP.example.com/callback, false",
            "CONFIDENTIAL, http://127.0.0.1/callback, true",
            "CONFIDENTIAL, http://127.0.0.1:51004/callback, false",
            "PUBLIC, http://127.0.0.1:51004/callback, true",
            "PUBLIC, http://localhost:51004/callback, true",
            "PUBLIC, http://localhost:51004/another, false",
            "PUBLIC, http://localhost:51004/callback?next=x, false",
            "PUBLIC, http://localhost:51004/callback#x, false",
            "PUBLIC, http://localhost:51004@evil.example/callback, false",
            "PUBLIC, http://evil.example:51004/callback, false",
            "PUBLIC, https://app.example.com:8443/callback, false",
            "PUBLIC, not a uri, false"})
    @DisplayName("takes a code only to a registered address, but to any port of the device of the user")
    void registered(ClientType type, String uri, boolean registered) {
        OAuthClientEntity client = OAuthClientSamples.webApp().type(type).redirectUris(Set.of(
                "https://app.example.com/callback",
                "http://127.0.0.1/callback",
                "http://localhost:3000/callback")).build();

        assertThat(ClientUris.isRegistered(client, uri)).isEqualTo(registered);
    }

    @ParameterizedTest
    @CsvSource({
            "https://app.example.com/bye, https://app.example.com/bye?state=a%20b%26c%2B%C3%A9",
            "https://app.example.com/bye?from=janus, https://app.example.com/bye?from=janus&state=a%20b%26c%2B%C3%A9",
            "com.example.app:/bye, com.example.app:/bye?state=a%20b%26c%2B%C3%A9"})
    @DisplayName("adds parameters to an address")
    void withQuery(String uri, String complete) {
        assertThat(ClientUris.withQuery(uri, Map.of("state", "a b&c+é"))).isEqualTo(complete);
        assertThat(ClientUris.withQuery(uri, Map.of())).isEqualTo(uri);
    }
}
