package org.janus.modules.oauth.application.service.token;

import org.janus.modules.authentication.application.dto.session.SessionAccess;
import org.janus.modules.authentication.port.in.token.IResolveSessionAccessUseCase;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ITokenSigner;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.application.dto.token.ActiveGrant;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ReadUserInfoUseCase")
class ReadUserInfoUseCaseTest {

    private static final OAuthClientEntity SHOP =
            OAuthClientSamples.webApp().scopes(Set.of("openid", "profile", "roles")).build();
    private static final UserEntity ANA =
            UserEntity.builder().id(UUID.randomUUID()).fullName("Ana Souza").email("ana@example.org").build();
    private static final UserGrant GRANT = UserGrantSamples.grant().userId(ANA.getId()).build();

    @Mock
    ITokenSigner tokenSigner;
    @Mock
    ActiveGrants grants;
    @Mock
    IResolveSessionAccessUseCase resolveAccess;
    @Spy
    TokenProperties properties = ConfigMappings.of(TokenProperties.class, Map.of(
            "janus.security.token.issuer", "https://id.example.org"));

    @InjectMocks
    ReadUserInfoUseCase useCase;

    private void token(String scope) {
        Map<String, Object> claims = new HashMap<>(Map.of("grant_id", GRANT.id().toString()));
        claims.put("scope", scope);
        when(tokenSigner.verify(TokenType.ACCESS, "https://id.example.org", "token")).thenReturn(Optional.of(claims));
    }

    @Test
    @DisplayName("tells what the token and the application may know, as it is now")
    void tells() {
        token("openid email profile roles");
        when(grants.find(GRANT.id())).thenReturn(Optional.of(new ActiveGrant(GRANT, SHOP, ANA)));
        when(resolveAccess.execute(ANA.getId(), GRANT.authentication()))
                .thenReturn(new SessionAccess(new UserAccess(Set.of("support"), List.of()), false));

        assertThat(useCase.execute("token").getData()).isEqualTo(Map.of(
                "sub", ANA.getId().toString(), "name", "Ana Souza", "roles", List.of("support")));
    }

    @Test
    @DisplayName("tells nothing for a token that is not of Janus, or not for it")
    void invalid() {
        when(tokenSigner.verify(any(), any(), any())).thenReturn(Optional.empty());

        assertThat(useCase.execute("token"))
                .returns(401, Result::getStatus).returns("invalid_token", Result::getCode);

        verifyNoInteractions(grants, resolveAccess);
    }

    @Test
    @DisplayName("tells nothing for the token of an application that acts for itself")
    void noUser() {
        when(tokenSigner.verify(any(), any(), any())).thenReturn(Optional.of(Map.of("scope", "openid")));

        assertThat(useCase.execute("token").getCode()).isEqualTo("invalid_token");

        verifyNoInteractions(grants, resolveAccess);
    }

    @Test
    @DisplayName("tells nothing for a token that ended before its time")
    void ended() {
        token("openid");
        when(grants.find(GRANT.id())).thenReturn(Optional.empty());

        assertThat(useCase.execute("token").getCode()).isEqualTo("invalid_token");
    }

    @Test
    @DisplayName("needs the scope that lets an application know who the user is")
    void scope() {
        token("profile");
        when(grants.find(GRANT.id())).thenReturn(Optional.of(new ActiveGrant(GRANT, SHOP, ANA)));

        assertThat(useCase.execute("token"))
                .returns(403, Result::getStatus).returns("insufficient_scope", Result::getCode);

        verifyNoInteractions(resolveAccess);
    }
}
