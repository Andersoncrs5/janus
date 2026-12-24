package org.janus.modules.oauth.application.service.token;

import jakarta.annotation.Nullable;
import org.janus.modules.authentication.application.dto.session.SessionAccess;
import org.janus.modules.authentication.port.in.token.IResolveSessionAccessUseCase;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ITokenSigner;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.application.dto.token.ActiveGrant;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserTokenIssuer")
class UserTokenIssuerTest {

    private static final String ISSUER = "https://id.example.org";
    private static final String API = "https://api.example.org";
    private static final UserEntity ANA = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp()
            .scopes(Set.of("openid", "roles", "orders:read", "orders:delete")).build();
    private static final UserGrant GRANT = UserGrantSamples.grant().userId(ANA.getId()).build();

    @Mock
    ITokenSigner tokenSigner;
    @Mock
    IdTokenIssuer idTokens;
    @Mock
    RefreshTokenIssuer refreshTokens;
    @Mock
    IResolveSessionAccessUseCase resolveAccess;
    @Spy
    TokenProperties properties = ConfigMappings.of(TokenProperties.class, Map.of(
            "janus.security.token.issuer", ISSUER, "janus.security.token.access-lifetime", "PT5M"));

    @InjectMocks
    UserTokenIssuer issuer;

    @Captor
    ArgumentCaptor<Map<String, Object>> claims;

    @BeforeEach
    void setUp() {
        UserAccess access = new UserAccess(Set.of("support", "admin"), List.of(
                new Grant("support", "orders:read", PermissionEffectEnum.ALLOW, null),
                new Grant("support", "users:read", PermissionEffectEnum.ALLOW, null)));
        when(resolveAccess.execute(ANA.getId(), GRANT.authentication())).thenReturn(new SessionAccess(access, false));
        when(tokenSigner.sign(eq(TokenType.ACCESS), any(), any()))
                .thenReturn(new SignedToken("signed", "id", OffsetDateTime.now()));
    }

    private OAuthTokens issue(UserGrant grant, String audience, @Nullable String nonce) {
        return issuer.issue(new ActiveGrant(grant, SHOP, ANA), audience, grant.scopes(), nonce);
    }

    private Map<String, Object> claimsOf(UserGrant grant) {
        issue(grant, API, "n-0S6");
        verify(tokenSigner).sign(eq(TokenType.ACCESS), claims.capture(), eq(Duration.ofMinutes(5)));
        return claims.getValue();
    }

    @Test
    @DisplayName("writes who logged in and how, which application has the token, and what it may do")
    void access() {
        UserGrant grant = GRANT.toBuilder().scopes(Set.of("orders:read")).build();

        assertThat(claimsOf(grant)).isEqualTo(Map.of(
                "sub", ANA.getId().toString(),
                "client_id", SHOP.getClientId(),
                "aud", List.of(API),
                "scope", "orders:read",
                "sid", GRANT.sessionId().toString(),
                "grant_id", GRANT.id().toString(),
                "auth_time", TestClock.START.getEpochSecond(),
                "amr", List.of("pwd"),
                "acr", "urn:janus:acr:1fa"));
    }

    @Test
    @DisplayName("lets the application ask Janus who the user is, when it asked for that")
    void openId() {
        assertThat(claimsOf(GRANT)).containsEntry("aud", List.of(API, ISSUER));
    }

    @Test
    @DisplayName("says that Janus is who the token is for only once")
    void ownAudience() {
        issue(GRANT, ISSUER, null);

        verify(tokenSigner).sign(any(), claims.capture(), any());
        assertThat(claims.getValue()).containsEntry("aud", List.of(ISSUER));
    }

    @Test
    @DisplayName("tells the roles of the user only to who asked for them")
    void roles() {
        assertThat(claimsOf(GRANT.toBuilder().scopes(Set.of("roles")).build()))
                .containsEntry("roles", List.of("admin", "support"));
    }

    @Test
    @DisplayName("gives no more than the user and the application may do now")
    void lessThanAllowed() {
        UserGrant grant = GRANT.toBuilder()
                .scopes(Set.of("openid", "orders:read", "orders:delete", "users:read")).build();

        OAuthTokens tokens = issue(grant, API, "n-0S6");

        assertThat(tokens).isEqualTo(OAuthTokens.builder()
                .accessToken("signed").tokenType("Bearer").expiresIn(300).scope("openid orders:read").build());
    }

    @Test
    @DisplayName("gives a token that is worth nothing when nothing is left")
    void nothingLeft() {
        UserGrant grant = GRANT.toBuilder().scopes(Set.of("orders:delete")).build();

        assertThat(issue(grant, API, null).scope()).isNull();

        verify(tokenSigner).sign(any(), claims.capture(), any());
        assertThat(claims.getValue()).doesNotContainKey("scope");
    }

    @Test
    @DisplayName("gives an ID token too, when the application wants to know who logged in")
    void idToken() {
        UserGrant grant = GRANT.toBuilder().scopes(Set.of("openid", "roles", "email")).build();
        when(idTokens.issue(any(), any(), any(), any(), any())).thenReturn("id token");

        assertThat(issue(grant, API, "n-0S6").idToken()).isEqualTo("id token");
        assertThat(issue(GRANT.toBuilder().scopes(Set.of("roles")).build(), API, null).idToken())
                .isNull();

        verify(idTokens, times(1)).issue(SHOP, grant,
                Map.of("sub", ANA.getId().toString(), "roles", List.of("admin", "support")), "signed", "n-0S6");
    }

    @Test
    @DisplayName("gives no more than the application wants now")
    void lessThanGranted() {
        OAuthTokens tokens = issuer.issue(new ActiveGrant(GRANT.toBuilder()
                .scopes(Set.of("openid", "roles", "orders:read")).build(), SHOP, ANA), API, Set.of("roles"), null);

        assertThat(tokens.scope()).isEqualTo("roles");
        verifyNoInteractions(idTokens);
    }

    @Test
    @DisplayName("lets an application go on without the user only when it is registered for that")
    void refreshToken() {
        when(refreshTokens.issue(GRANT)).thenReturn("refresh token");
        OAuthClientEntity simple =
                OAuthClientSamples.webApp().grantTypes(Set.of(GrantType.AUTHORIZATION_CODE)).build();

        assertThat(issue(GRANT, API, null).refreshToken()).isEqualTo("refresh token");
        assertThat(issuer.issue(new ActiveGrant(GRANT, simple, ANA), API, Set.of("openid"), null).refreshToken())
                .isNull();

        verify(refreshTokens, times(1)).issue(any());
    }

    @Test
    @DisplayName("says nothing about a session that Janus forgot")
    void withoutSession() {
        assertThat(claimsOf(GRANT.toBuilder().sessionId(null).build())).doesNotContainKey("sid");
    }
}
