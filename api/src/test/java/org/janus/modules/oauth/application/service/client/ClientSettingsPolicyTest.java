package org.janus.modules.oauth.application.service.client;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.janus.modules.authorization.port.in.permission.IFindActivePermissionsUseCase;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.oauth.OAuthClientSamples.service;
import static org.janus.modules.oauth.OAuthClientSamples.webApp;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ClientSettingsPolicy")
class ClientSettingsPolicyTest {

    private static final Caller OPERATOR = Caller.builder()
            .userId(UUID.randomUUID())
            .permissions(Set.of("oauth-clients:create", "users:read"))
            .build();
    private static final Caller MASTER = Caller.builder().userId(UUID.randomUUID()).roles(Set.of("master")).build();

    @Mock
    IFindActivePermissionsUseCase findPermissions;

    @Spy
    TokenProperties properties =
            ConfigMappings.of(TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.example.com"));

    @InjectMocks
    ClientSettingsPolicy policy;

    @Test
    @DisplayName("lets an operator give what they have")
    void allows() {
        when(findPermissions.execute(Set.of("users:read"))).thenReturn(Set.of("users:read"));

        assertThat(policy.check(webApp().scopes(Set.of("openid", "users:read")).build(), OPERATOR).isSuccess()).isTrue();
    }

    @Test
    @DisplayName("does not let an operator give what they do not have, unless they are a master")
    void operator() {
        OAuthClientEntity client = service("users:read", "users:delete", "audit:read").build();
        when(findPermissions.execute(client.getScopes())).thenReturn(client.getScopes());

        assertThat(policy.check(client, OPERATOR))
                .returns(403, Result::getStatus)
                .returns("You cannot do this to an application that can do more than you: audit:read, users:delete",
                        Result::getError);
        assertThat(policy.check(client, MASTER).isSuccess()).isTrue();
    }

    @Test
    @DisplayName("says everything that is wrong with the settings, also the scopes that nobody knows")
    void invalid() {
        when(findPermissions.execute(Set.of("users:raed", "a"))).thenReturn(Set.of());

        assertThat(policy.check(service("users:raed", "a").audiences(List.of("janus"))
                .grantTypes(Set.of(GrantType.CLIENT_CREDENTIALS, GrantType.REFRESH_TOKEN)).build(), MASTER))
                .returns(400, Result::getStatus)
                .extracting(Result::getFieldErrors, InstanceOfAssertFactories.list(FieldError.class))
                .containsExactly(
                        new FieldError("grantTypes", "cannot have REFRESH_TOKEN without AUTHORIZATION_CODE"),
                        new FieldError("scopes", "must be permissions, or the scopes of OpenID Connect. Nobody knows: "
                                + "a, users:raed"));
    }
}
