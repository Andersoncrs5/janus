package org.janus.modules.oauth.adapter.in.web;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.assertj.core.api.MapAssert;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.port.in.token.IGiveTokensUseCase;
import org.janus.shared.infrastructure.properties.PublicAddress;
import org.janus.shared.infrastructure.properties.PublicAddressSamples;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("DiscoveryController")
class DiscoveryControllerTest {

    @Mock
    IGiveTokensUseCase giveTokens;
    @Mock
    IRegisterUseCase register;
    @Spy
    PublicAddress address = PublicAddressSamples.address("https://id.example.org");

    @InjectMocks
    DiscoveryController controller;

    private MapAssert<String, Object> assertThatMetadata() {
        return assertThat(controller.openIdConfiguration().getEntity())
                .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class));
    }

    @Test
    @DisplayName("tells an application where everything is, and what Janus can do")
    void describes() {
        when(giveTokens.grantTypes()).thenReturn(
                EnumSet.of(GrantType.CLIENT_CREDENTIALS, GrantType.AUTHORIZATION_CODE));

        assertThatMetadata().containsExactlyInAnyOrderEntriesOf(Map.ofEntries(
                entry("issuer", "https://id.example.org"),
                entry("authorization_endpoint", "https://id.example.org/oauth2/authorize"),
                entry("token_endpoint", "https://id.example.org/oauth2/token"),
                entry("userinfo_endpoint", "https://id.example.org/oauth2/userinfo"),
                entry("jwks_uri", "https://id.example.org/.well-known/jwks.json"),
                entry("scopes_supported", List.of("openid", "profile", "email", "roles", "offline_access")),
                entry("claims_supported", List.of("sub", "name", "preferred_username", "email", "email_verified",
                        "roles", "auth_time", "amr", "acr", "sid")),
                entry("response_types_supported", List.of("code")),
                entry("response_modes_supported", List.of("query", "fragment", "form_post")),
                entry("grant_types_supported", List.of("authorization_code", "client_credentials")),
                entry("token_endpoint_auth_methods_supported",
                        List.of("client_secret_basic", "client_secret_post", "none")),
                entry("revocation_endpoint", "https://id.example.org/oauth2/revoke"),
                entry("revocation_endpoint_auth_methods_supported",
                        List.of("client_secret_basic", "client_secret_post", "none")),
                entry("introspection_endpoint", "https://id.example.org/oauth2/introspect"),
                entry("introspection_endpoint_auth_methods_supported",
                        List.of("client_secret_basic", "client_secret_post")),
                entry("end_session_endpoint", "https://id.example.org/oauth2/logout"),
                entry("backchannel_logout_supported", true),
                entry("backchannel_logout_session_supported", true),
                entry("code_challenge_methods_supported", List.of("S256")),
                entry("prompt_values_supported", List.of("none", "login", "consent", "select_account")),
                entry("acr_values_supported", List.of("urn:janus:acr:1fa", "urn:janus:acr:2fa")),
                entry("subject_types_supported", List.of("public")),
                entry("id_token_signing_alg_values_supported", List.of("RS256")),
                entry("authorization_response_iss_parameter_supported", true),
                entry("claims_parameter_supported", false),
                entry("request_parameter_supported", false),
                entry("request_uri_parameter_supported", false)));
    }

    @Test
    @DisplayName("offers to create an account only while anybody can")
    void openRegistration() {
        when(register.isOpen()).thenReturn(true);

        assertThatMetadata().containsEntry(
                "prompt_values_supported", List.of("none", "login", "consent", "select_account", "create"));
    }
}
