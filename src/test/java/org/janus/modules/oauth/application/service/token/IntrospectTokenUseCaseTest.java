package org.janus.modules.oauth.application.service.token;

import jakarta.annotation.Nullable;
import org.assertj.core.api.MapAssert;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.token.ActiveApplication;
import org.janus.modules.oauth.application.dto.token.ActiveGrant;
import org.janus.modules.oauth.application.dto.token.IssuedToken;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.OAuthRefreshToken;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.shared.domain.result.Result;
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
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("IntrospectTokenUseCase")
class IntrospectTokenUseCaseTest {

    private static final OffsetDateTime NOW = TestClock.START.atOffset(ZoneOffset.UTC);
    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp()
            .id(UUID.randomUUID()).clientId("shop").audiences(List.of("orders-api"))
            .scopes(Set.of("openid", "roles", "orders:read", "orders:delete")).build();
    private static final OAuthClientEntity PAYROLL =
            OAuthClientSamples.service().id(UUID.randomUUID()).clientId("payroll").build();
    private static final AuthenticatedClient THE_SHOP = who("shop");
    private static final AuthenticatedClient THE_API = who("orders-api");
    private static final UserEntity ANA = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final UserGrant GRANT = UserGrantSamples.grant()
            .userId(ANA.getId()).clientId(SHOP.getId()).scopes(Set.of("openid", "roles", "orders:delete")).build();
    private static final ActiveGrant ACTIVE = new ActiveGrant(
            GRANT, SHOP, ANA, new UserAccess(Set.of("support"), List.of()));

    @Mock
    TokenReader tokens;
    @Mock
    ActiveGrants grants;
    @Mock
    ActiveApplications applications;
    @Spy
    AudiencePolicy audiences = new AudiencePolicy(ConfigMappings.of(
            TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.example.org")));
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    IntrospectTokenUseCase useCase;

    private static AuthenticatedClient who(String clientId) {
        return new AuthenticatedClient(
                OAuthClientSamples.service().clientId(clientId).build(), UUID.randomUUID());
    }

    private static Map<String, Object> claimsOfAna(String audience) {
        return Map.of(
                "sub", ANA.getId().toString(),
                "client_id", "shop",
                "aud", List.of(audience, "https://id.example.org"),
                "scope", "openid orders:delete roles",
                "roles", List.of("admin", "support"),
                "exp", 1893457500L);
    }

    private MapAssert<String, Object> answerTo(AuthenticatedClient caller, IssuedToken token) {
        when(tokens.read("token")).thenReturn(Optional.ofNullable(token));
        Result<Map<String, Object>> result = useCase.execute(caller, "token");
        assertThat(result.getStatus()).isEqualTo(200);
        return assertThat(result.getData());
    }

    @Test
    @DisplayName("tells an API what a token for it says, with what the user and the application may do now")
    void toTheApi() {
        when(grants.find(GRANT.id())).thenReturn(Optional.of(ACTIVE));

        answerTo(THE_API, new IssuedToken.OfUser(GRANT.id(), claimsOfAna("orders-api")))
                .containsExactlyInAnyOrderEntriesOf(Map.of(
                        "active", true,
                        "token_type", "Bearer",
                        "sub", ANA.getId().toString(),
                        "client_id", "shop",
                        "aud", List.of("orders-api", "https://id.example.org"),
                        "scope", "openid roles",
                        "roles", List.of("support"),
                        "exp", 1893457500L));
    }

    @Test
    @DisplayName("tells an application about its own token")
    void toTheApplication() {
        when(grants.find(GRANT.id())).thenReturn(Optional.of(ACTIVE));

        answerTo(THE_SHOP, new IssuedToken.OfUser(GRANT.id(), claimsOfAna("orders-api")))
                .containsEntry("active", true);
    }

    @Test
    @DisplayName("says nothing about scopes when none is left")
    void nothingLeft() {
        when(grants.find(GRANT.id())).thenReturn(Optional.of(ACTIVE));

        answerTo(THE_API, new IssuedToken.OfUser(GRANT.id(), Map.of(
                "client_id", "shop", "aud", "orders-api", "scope", "orders:delete", "roles", List.of("admin"))))
                .containsEntry("active", true)
                .doesNotContainKeys("scope", "roles");
    }

    static Stream<Arguments> tokensThatAreNotGood() {
        return Stream.of(
                argumentSet("is for somebody else", who("bank"), "orders-api", ACTIVE),
                argumentSet("comes from a login that ended", THE_API, "orders-api", null),
                argumentSet("is for an API that the application may not use anymore", who("bank"), "bank", ACTIVE));
    }

    @ParameterizedTest
    @MethodSource("tokensThatAreNotGood")
    @DisplayName("says only that a token is not good when it")
    void notGood(AuthenticatedClient caller, String audience, @Nullable ActiveGrant active) {
        when(grants.find(GRANT.id())).thenReturn(Optional.ofNullable(active));

        answerTo(caller, new IssuedToken.OfUser(GRANT.id(), claimsOfAna(audience)))
                .containsExactly(entry("active", false));
    }

    @Test
    @DisplayName("says only that a text that is no token is not good")
    void unknown() {
        answerTo(THE_API, null).containsExactly(entry("active", false));
    }

    @Test
    @DisplayName("tells about the token of an application for itself while the application may have it")
    void ofApplication() {
        Map<String, Object> claims =
                Map.of("sub", "payroll", "client_id", "payroll", "aud", "orders-api", "scope", "a:read b:read");
        when(applications.find(claims))
                .thenReturn(Optional.of(new ActiveApplication(PAYROLL, UUID.randomUUID(), Set.of("a:read"))))
                .thenReturn(Optional.empty());

        answerTo(THE_API, new IssuedToken.OfApplication(claims))
                .containsEntry("active", true).containsEntry("sub", "payroll").containsEntry("scope", "a:read");
        answerTo(THE_API, new IssuedToken.OfApplication(claims)).containsExactly(entry("active", false));
    }

    @Test
    @DisplayName("tells an application whether its refresh token still works")
    void refreshToken() {
        when(grants.find(GRANT.id())).thenReturn(Optional.of(ACTIVE));

        answerTo(THE_SHOP, new IssuedToken.Refresh(new OAuthRefreshToken(GRANT.id(), null, NOW.plusDays(1))))
                .containsExactlyInAnyOrderEntriesOf(Map.of(
                        "active", true,
                        "client_id", "shop",
                        "sub", ANA.getId().toString(),
                        "scope", "openid roles",
                        "exp", NOW.plusDays(1).toEpochSecond()));
        answerTo(THE_API, new IssuedToken.Refresh(new OAuthRefreshToken(GRANT.id(), null, NOW.plusDays(1))))
                .containsExactly(entry("active", false));
    }

    static Stream<Arguments> oldRefreshTokens() {
        return Stream.of(
                argumentSet("used", new OAuthRefreshToken(GRANT.id(), NOW.minusSeconds(1), NOW.plusDays(1))),
                argumentSet("expired", new OAuthRefreshToken(GRANT.id(), null, NOW)));
    }

    @ParameterizedTest
    @MethodSource("oldRefreshTokens")
    @DisplayName("knows that a refresh token does not work anymore when it is")
    void oldRefreshToken(OAuthRefreshToken token) {
        answerTo(THE_SHOP, new IssuedToken.Refresh(token)).containsExactly(entry("active", false));

        verifyNoInteractions(grants);
    }

    @Test
    @DisplayName("tells nothing to an application that cannot prove who it is")
    void publicApplication() {
        AuthenticatedClient app = new AuthenticatedClient(OAuthClientSamples.mobileApp().build(), null);

        assertThat(useCase.execute(app, "token"))
                .returns(401, Result::getStatus)
                .returns("invalid_client", Result::getCode);

        verifyNoInteractions(tokens);
    }

    @Test
    @DisplayName("needs a token")
    void missing() {
        assertThat(useCase.execute(THE_API, null))
                .returns(400, Result::getStatus)
                .returns("invalid_request", Result::getCode);
    }
}
