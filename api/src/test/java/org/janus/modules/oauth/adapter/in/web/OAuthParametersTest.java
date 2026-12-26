package org.janus.modules.oauth.adapter.in.web;

import jakarta.ws.rs.core.MultivaluedHashMap;
import jakarta.ws.rs.core.MultivaluedMap;
import org.janus.modules.oauth.application.dto.client.ClientAuthentication;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("OAuthParameters")
class OAuthParametersTest {

    private static OAuthParameters of(String... namesAndValues) {
        MultivaluedMap<String, String> form = new MultivaluedHashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            form.add(namesAndValues[i], namesAndValues[i + 1]);
        }
        return new OAuthParameters(form);
    }

    private static String basic(String credentials) {
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("gives each parameter once, and takes an empty one for a missing one")
    void parameters() {
        OAuthParameters parameters = of("scope", " users:read  roles:read ", "resource", "");

        assertThat(parameters.get("resource")).isNull();
        assertThat(parameters.get("grant_type")).isNull();
        assertThat(parameters.words("scope")).containsExactly("users:read", "roles:read");
        assertThat(parameters.words("audience")).isEmpty();
        assertThat(parameters.repeated()).isEmpty();
        assertThat(of("scope", "a", "scope", "a").repeated()).contains("scope");
    }

    static Stream<Arguments> authentications() {
        return Stream.of(
                argumentSet("in the header", basic("my%2Dapp:a%3Ab+c"), of(), "my-app", "a:b c"),
                argumentSet("in the header, with the same id in the form",
                        basic("app:secret"), of("client_id", "app"), "app", "secret"),
                argumentSet("in the form", null, of("client_id", "app", "client_secret", "secret"), "app", "secret"),
                argumentSet("without a secret", null, of("client_id", "app"), "app", null),
                argumentSet("in the header, with an empty secret", basic("app:"), of(), "app", null));
    }

    @ParameterizedTest
    @MethodSource("authentications")
    @DisplayName("reads who the application says it is")
    void authentication(String header, OAuthParameters parameters, String clientId, String secret) {
        assertThat(parameters.authentication(header).getData()).isEqualTo(new ClientAuthentication(clientId, secret));
    }

    static Stream<Arguments> wrongAuthentications() {
        return Stream.of(
                argumentSet("nobody", null, of(), "invalid_client"),
                argumentSet("a secret of nobody", null, of("client_secret", "secret"), "invalid_client"),
                argumentSet("another scheme", "Bearer token", of("client_id", "app"), "invalid_client"),
                argumentSet("no base64", "Basic ???", of(), "invalid_client"),
                argumentSet("no secret at all", basic("app"), of(), "invalid_client"),
                argumentSet("a wrong encoding", basic("app%:secret"), of(), "invalid_client"),
                argumentSet("twice", basic("app:secret"), of("client_secret", "secret"), "invalid_request"),
                argumentSet("as two", basic("app:secret"), of("client_id", "other"), "invalid_request"));
    }

    @ParameterizedTest
    @MethodSource("wrongAuthentications")
    @DisplayName("refuses who does not say clearly which application it is")
    void wrongAuthentication(String header, OAuthParameters parameters, String code) {
        assertThat(parameters.authentication(header)).returns(code, Result::getCode);
    }

    @Test
    @DisplayName("go in an address in the same order, with another value for one of them")
    void changes() {
        OAuthParameters parameters = OAuthParameters.parse("z=1&prompt=login+consent&a=%C3%A9%26&state=x%20y&empty=");

        assertThat(parameters.get("a")).isEqualTo("é&");
        assertThat(parameters.with("prompt", "consent").with("since", "5").toQuery())
                .isEqualTo("z=1&prompt=consent&a=%C3%A9%26&state=x+y&empty=&since=5");
        assertThat(parameters.with("prompt", null).toQuery()).isEqualTo("z=1&a=%C3%A9%26&state=x+y&empty=");
        assertThat(parameters.get("prompt")).isEqualTo("login consent");
    }
}
