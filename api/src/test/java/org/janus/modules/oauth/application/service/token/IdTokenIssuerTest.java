package org.janus.modules.oauth.application.service.token;

import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("IdTokenIssuer")
class IdTokenIssuerTest {

    /**
     * The example of OpenID Connect Core 1.0, appendix A.3.
     */
    private static final String ACCESS_TOKEN = "jHkWEdUXMU1BwAsC4vtUsZwnNvTIxEl0z9K3vx5KF0Y";
    private static final String HASH = "77QmUPtjPfzWtF2AnpK9RQ";
    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp().build();

    @Mock
    ISignTokensUseCase tokenSigner;
    @Spy
    TokenProperties properties = ConfigMappings.of(TokenProperties.class, Map.of(
            "janus.security.token.issuer", "https://id.example.org", "janus.security.token.access-lifetime", "PT5M"));

    @InjectMocks
    IdTokenIssuer issuer;

    @Captor
    ArgumentCaptor<Map<String, Object>> claims;

    @Test
    @DisplayName("tells the application who logged in, when and how, and which access token goes with this")
    void issues() {
        UserGrant grant = UserGrantSamples.grant().build();
        when(tokenSigner.sign(eq(TokenType.ID), any(), eq(Duration.ofMinutes(5))))
                .thenReturn(new SignedToken("signed", "id", OffsetDateTime.now()));

        String token = issuer.issue(SHOP, grant, Map.of("sub", "ana", "name", "Ana"), ACCESS_TOKEN, "n-0S6");

        assertThat(token).isEqualTo("signed");
        verify(tokenSigner).sign(any(), claims.capture(), any());
        assertThat(claims.getValue()).isEqualTo(Map.of(
                "sub", "ana",
                "name", "Ana",
                "aud", SHOP.getClientId(),
                "auth_time", TestClock.START.getEpochSecond(),
                "amr", List.of("pwd"),
                "acr", "urn:janus:acr:1fa",
                "sid", grant.sessionId().toString(),
                "nonce", "n-0S6",
                "at_hash", HASH));
    }

    @Test
    @DisplayName("has no nonce when the application sent none")
    void withoutNonce() {
        when(tokenSigner.sign(any(), any(), any())).thenReturn(new SignedToken("signed", "id", OffsetDateTime.now()));

        issuer.issue(SHOP, UserGrantSamples.grant().build(), Map.of("sub", "ana"), ACCESS_TOKEN, null);

        verify(tokenSigner).sign(any(), claims.capture(), any());
        assertThat(claims.getValue()).doesNotContainKey("nonce");
    }
}
