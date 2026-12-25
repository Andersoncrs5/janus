package org.janus.modules.oauth.application.service.token;

import jakarta.annotation.Nullable;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.token.ActiveGrant;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.application.dto.token.TokenRequest;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.OAuthRefreshToken;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.out.OAuthRefreshTokenRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.OAuthProperties;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RefreshTokenGrant")
class RefreshTokenGrantTest {

    private static final String API = "https://api.example.org";
    private static final String HASH = SecretTokens.hash("secret");
    private static final OffsetDateTime NOW = TestClock.START.atOffset(ZoneOffset.UTC);
    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp()
            .id(UUID.randomUUID()).audiences(List.of(API, "https://stock.example.org")).build();
    private static final AuthenticatedClient CLIENT = new AuthenticatedClient(SHOP, null);
    private static final UserEntity ANA = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final UserGrant GRANT = UserGrantSamples.grant()
            .clientId(SHOP.getId()).userId(ANA.getId()).scopes(Set.of("openid", "email")).build();
    private static final ActiveGrant ACTIVE = new ActiveGrant(GRANT, SHOP, ANA, UserAccess.NONE);
    private static final OAuthTokens TOKENS = OAuthTokens.builder().accessToken("token").build();

    @Mock
    OAuthRefreshTokenRepository refreshTokens;
    @Mock
    ActiveGrants grants;
    @Mock
    UserTokenIssuer tokens;
    @Spy
    AudiencePolicy audiences = new AudiencePolicy(ConfigMappings.of(
            TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.example.org")));
    @Spy
    OAuthProperties properties = ConfigMappings.of(OAuthProperties.class, Map.of());
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    RefreshTokenGrant grant;

    private static TokenRequest.TokenRequestBuilder request() {
        return TokenRequest.builder().grantType("refresh_token").scopes(Set.of()).refreshToken("secret");
    }

    private void found(@Nullable OffsetDateTime usedAt, OffsetDateTime expiresAt) {
        when(refreshTokens.findForUpdate(HASH))
                .thenReturn(Optional.of(new OAuthRefreshToken(GRANT.id(), usedAt, expiresAt)));
    }

    @Test
    @DisplayName("gives the next tokens of the login, and records that the application is still there")
    void gives() {
        found(null, NOW.plusDays(1));
        when(grants.find(GRANT.id())).thenReturn(Optional.of(ACTIVE));
        when(tokens.issue(ACTIVE, API, Set.of("openid", "email"), null)).thenReturn(TOKENS);

        assertThat(grant.give(CLIENT, request().build()).getData()).isSameAs(TOKENS);

        InOrder order = inOrder(refreshTokens, grants, tokens);
        order.verify(refreshTokens).findForUpdate(HASH);
        order.verify(refreshTokens).use(HASH, NOW);
        order.verify(grants).use(GRANT);
        order.verify(tokens).issue(any(), any(), any(), any());
    }

    @Test
    @DisplayName("gives an application less than it may have, for the API that it says")
    void less() {
        found(null, NOW.plusDays(1));
        when(grants.find(GRANT.id())).thenReturn(Optional.of(ACTIVE));
        when(tokens.issue(ACTIVE, "https://stock.example.org", Set.of("email"), null)).thenReturn(TOKENS);

        assertThat(grant.give(CLIENT, request()
                .scopes(Set.of("email")).resource("https://stock.example.org").build()).getData()).isSameAs(TOKENS);
    }

    @Test
    @DisplayName("gives tokens again to an application that did not get the answer")
    void lostAnswer() {
        found(NOW.minusSeconds(30), NOW.plusDays(1));
        when(grants.find(GRANT.id())).thenReturn(Optional.of(ACTIVE));
        when(tokens.issue(any(), any(), any(), any())).thenReturn(TOKENS);

        assertThat(grant.give(CLIENT, request().build()).getData()).isSameAs(TOKENS);

        verify(grants, never()).endStolen(any());
    }

    @Test
    @DisplayName("ends everything when a token comes back later, because somebody else has it")
    void stolen() {
        found(NOW.minusSeconds(31), NOW.plusDays(1));
        when(grants.find(GRANT.id())).thenReturn(Optional.of(ACTIVE));

        assertThat(grant.give(CLIENT, request().build())).returns("invalid_grant", Result::getCode);

        verify(grants).endStolen(GRANT.id());
        verify(refreshTokens, never()).use(any(), any());
        verifyNoInteractions(tokens);
    }

    @Test
    @DisplayName("needs a token")
    void missing() {
        assertThat(grant.give(CLIENT, request().refreshToken(null).build()).getCode()).isEqualTo("invalid_request");

        verifyNoInteractions(refreshTokens, grants, tokens);
    }

    @Test
    @DisplayName("gives nothing for a token that nobody got")
    void unknown() {
        when(refreshTokens.findForUpdate(HASH)).thenReturn(Optional.empty());

        assertThat(grant.give(CLIENT, request().build())).returns("invalid_grant", Result::getCode);

        verifyNoInteractions(grants, tokens);
    }

    static Stream<Arguments> refused() {
        ActiveGrant ofAnother = new ActiveGrant(
                GRANT, OAuthClientSamples.webApp().id(UUID.randomUUID()).build(), ANA, UserAccess.NONE);
        return Stream.of(
                argumentSet("what it comes from ended", null, NOW.plusDays(1), request(), "invalid_grant"),
                argumentSet("it is of another application", ofAnother, NOW.plusDays(1), request(), "invalid_grant"),
                argumentSet("nobody used it for long", ACTIVE, NOW, request(), "invalid_grant"),
                argumentSet("the application wants more than the user allowed", ACTIVE, NOW.plusDays(1),
                        request().scopes(Set.of("openid", "profile")), "invalid_scope"),
                argumentSet("the application may not use the API", ACTIVE, NOW.plusDays(1),
                        request().resource("https://bank.example.org"), "invalid_target"));
    }

    @ParameterizedTest
    @MethodSource("refused")
    @DisplayName("gives nothing, and leaves the token as it is, when")
    void refused(@Nullable ActiveGrant active, OffsetDateTime expiresAt, TokenRequest.TokenRequestBuilder request,
                 String error) {
        found(null, expiresAt);
        when(grants.find(GRANT.id())).thenReturn(Optional.ofNullable(active));

        assertThat(grant.give(CLIENT, request.build())).returns(error, Result::getCode).returns(400, Result::getStatus);

        verify(refreshTokens, never()).use(any(), any());
        verifyNoMoreInteractions(grants, tokens);
    }
}
