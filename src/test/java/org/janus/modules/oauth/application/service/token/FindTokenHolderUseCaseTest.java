package org.janus.modules.oauth.application.service.token;

import jakarta.annotation.Nullable;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.application.dto.token.ActiveApplication;
import org.janus.modules.oauth.application.dto.token.ActiveGrant;
import org.janus.modules.oauth.application.dto.token.IssuedToken;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("FindTokenHolderUseCase")
class FindTokenHolderUseCaseTest {

    private static final OffsetDateTime EXPIRES_AT = OffsetDateTime.parse("2030-01-01T00:00:00Z");
    private static final OffsetDateTime LOGIN = OffsetDateTime.parse("2029-12-31T20:00:00Z");
    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp()
            .id(UUID.randomUUID()).clientId("shop").audiences(List.of("orders-api"))
            .scopes(Set.of("openid", "roles", "orders:read", "orders:delete")).build();
    private static final UserEntity ANA = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final UserGrant GRANT = UserGrantSamples.grant()
            .userId(ANA.getId()).clientId(SHOP.getId())
            .authentication(new Authentication(LOGIN, Set.of(AuthenticationMethod.PASSWORD))).build();
    private static final ActiveGrant ACTIVE = new ActiveGrant(GRANT, SHOP, ANA, new UserAccess(Set.of("support"),
            List.of(new Grant("support", "orders:read", PermissionEffectEnum.ALLOW, null),
                    new Grant("support", "users:read", PermissionEffectEnum.ALLOW, null))));

    @Mock
    TokenReader tokens;
    @Mock
    ActiveGrants grants;
    @Mock
    ActiveApplications applications;
    @Spy
    AudiencePolicy audiences = new AudiencePolicy(ConfigMappings.of(
            TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.example.org")));

    @InjectMocks
    FindTokenHolderUseCase useCase;

    private void tokenIs(@Nullable IssuedToken token) {
        when(tokens.read("token")).thenReturn(Optional.ofNullable(token));
    }

    private static IssuedToken ofAna(String scopes, String audience) {
        return new IssuedToken.OfUser(GRANT.id(), Map.of("sub", ANA.getId().toString(), "client_id", "shop",
                "aud", audience, "scope", scopes, "exp", EXPIRES_AT.toEpochSecond()));
    }

    @Test
    @DisplayName("knows the user behind an application, with what both of them and the token may do")
    void user() {
        tokenIs(ofAna("openid roles orders:read orders:delete", "orders-api"));
        when(grants.find(GRANT.id())).thenReturn(Optional.of(ACTIVE));

        assertThat(useCase.execute("token", "orders-api")).contains(Caller.builder()
                .type(Caller.Type.DELEGATED)
                .credentialId(GRANT.id())
                .userId(ANA.getId())
                .applicationId(SHOP.getId())
                .roles(Set.of("support"))
                .permissions(Set.of("orders:read"))
                .loggedInAt(LOGIN)
                .expiresAt(EXPIRES_AT)
                .build());
    }

    @Test
    @DisplayName("tells no roles that the application did not ask for")
    void withoutRoles() {
        tokenIs(ofAna("openid orders:read", "orders-api"));
        when(grants.find(GRANT.id())).thenReturn(Optional.of(ACTIVE));

        assertThat(useCase.execute("token", "orders-api")).get()
                .returns(Set.of(), Caller::roles)
                .returns(Set.of("orders:read"), Caller::permissions);
    }

    @Test
    @DisplayName("knows an application that acts for itself")
    void application() {
        Map<String, Object> claims = Map.of("sub", "payroll", "client_id", "payroll", "aud", List.of("orders-api"),
                "exp", EXPIRES_AT.toEpochSecond());
        ActiveApplication payroll = new ActiveApplication(
                OAuthClientSamples.service().id(UUID.randomUUID()).build(), UUID.randomUUID(), Set.of("orders:read"));
        tokenIs(new IssuedToken.OfApplication(claims));
        when(applications.find(claims)).thenReturn(Optional.of(payroll));

        assertThat(useCase.execute("token", "orders-api")).contains(Caller.builder()
                .type(Caller.Type.APPLICATION)
                .credentialId(payroll.secretId())
                .applicationId(payroll.client().getId())
                .permissions(Set.of("orders:read"))
                .expiresAt(EXPIRES_AT)
                .build());
        verifyNoInteractions(grants);
    }

    static Stream<Arguments> others() {
        return Stream.of(
                argumentSet("is no token", (Object) null),
                argumentSet("is for another API", ofAna("orders:read", "stock-api")),
                argumentSet("changes for tokens, and is for nobody but the application",
                        new IssuedToken.Refresh(null)),
                argumentSet("is an application for another API", new IssuedToken.OfApplication(
                        Map.of("client_id", "payroll", "aud", "stock-api"))));
    }

    @ParameterizedTest
    @MethodSource("others")
    @DisplayName("does not even look for who has a text that")
    void others(@Nullable IssuedToken token) {
        tokenIs(token);

        assertThat(useCase.execute("token", "orders-api")).isEmpty();
        verifyNoInteractions(grants, applications);
    }

    @Test
    @DisplayName("knows nobody after the login ended, or when the application may not use the API anymore")
    void ended() {
        tokenIs(ofAna("orders:read", "orders-api"));
        OAuthClientEntity moved = OAuthClientSamples.webApp().audiences(List.of("stock-api")).build();
        when(grants.find(GRANT.id()))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(new ActiveGrant(GRANT, moved, ANA, UserAccess.NONE)));

        assertThat(useCase.execute("token", "orders-api")).isEmpty();
        assertThat(useCase.execute("token", "orders-api")).isEmpty();
        verify(grants, times(2)).find(GRANT.id());
    }
}
