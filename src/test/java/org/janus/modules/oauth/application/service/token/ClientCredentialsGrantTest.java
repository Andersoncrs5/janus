package org.janus.modules.oauth.application.service.token;

import org.janus.modules.authorization.port.in.permission.IFindActivePermissionsUseCase;
import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.application.dto.token.TokenRequest;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.oauth.OAuthClientSamples.webApp;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ClientCredentialsGrant")
class ClientCredentialsGrantTest {

    private static final UUID SECRET = UUID.randomUUID();

    @Mock
    IFindActivePermissionsUseCase findPermissions;
    @Mock
    AudiencePolicy audiences;
    @Mock
    ISignTokensUseCase tokenSigner;
    @Spy
    TokenProperties properties =
            ConfigMappings.of(TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.janus.org"));

    @InjectMocks
    ClientCredentialsGrant grant;

    @Captor
    ArgumentCaptor<Map<String, Object>> claims;

    private final OAuthClientEntity client =
            webApp().scopes(Set.of("openid", "users:read", "roles:read", "roles:update")).build();

    private Result<OAuthTokens> ask(String... scopes) {
        return grant.give(new AuthenticatedClient(client, SECRET),
                TokenRequest.builder().scopes(Set.of(scopes)).resource("billing").build());
    }

    private void signing() {
        when(audiences.audienceOf(client, "billing")).thenReturn(Result.ok("billing"));
        when(tokenSigner.sign(eq(TokenType.ACCESS), claims.capture(), eq(Duration.ofMinutes(15))))
                .thenReturn(new SignedToken("signed", "id", OffsetDateTime.MAX));
    }

    @Test
    @DisplayName("gives a token that says which application it is of, for whom, and what it may do")
    void gives() {
        when(findPermissions.execute(Set.of("users:read", "roles:read")))
                .thenReturn(Set.of("users:read", "roles:read"));
        signing();

        assertThat(ask("users:read", "roles:read").getData())
                .isEqualTo(OAuthTokens.builder()
                        .accessToken("signed").tokenType("Bearer").expiresIn(900).scope("roles:read users:read")
                        .build());

        assertThat(claims.getValue()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "sub", client.getClientId(),
                "client_id", client.getClientId(),
                "secret_id", SECRET.toString(),
                "aud", "billing",
                "scope", "roles:read users:read"));
    }

    @Test
    @DisplayName("gives everything that is for itself when it does not say what it needs, less what is turned off")
    void everything() {
        when(findPermissions.execute(Set.of("users:read", "roles:read", "roles:update")))
                .thenReturn(Set.of("users:read"));
        signing();

        assertThat(ask().getData().scope()).isEqualTo("users:read");
    }

    @Test
    @DisplayName("leaves the scope out when there is none")
    void nothing() {
        client.setScopes(Set.of());
        when(findPermissions.execute(Set.of())).thenReturn(Set.of());
        signing();

        assertThat(ask().getData().scope()).isNull();
        assertThat(claims.getValue()).doesNotContainKey("scope");
    }

    @ParameterizedTest
    @ValueSource(strings = {"users:delete", "openid", "everything"})
    @DisplayName("refuses what the application may not ask for itself, because nobody logs in")
    void tooMuch(String scope) {
        assertThat(ask("users:read", scope))
                .returns(400, Result::getStatus)
                .returns("invalid_scope", Result::getCode);

        verifyNoInteractions(findPermissions, audiences, tokenSigner);
    }

    @Test
    @DisplayName("refuses who the application may not talk to")
    void wrongAudience() {
        when(findPermissions.execute(Set.of("users:read"))).thenReturn(Set.of("users:read"));
        when(audiences.audienceOf(client, "billing")).thenReturn(OAuthError.INVALID_TARGET.because("No"));

        assertThat(ask("users:read")).returns("invalid_target", Result::getCode);

        verifyNoInteractions(tokenSigner);
    }
}
