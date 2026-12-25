package org.janus.modules.oauth.application.dto.token;

import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("ActiveGrant")
class ActiveGrantTest {

    private static final UserEntity ANA =
            UserEntity.builder().id(UUID.randomUUID()).fullName("Ana Souza").email("ana@example.org").build();
    private static final UserAccess ACCESS = new UserAccess(Set.of("support"), List.of(
            new Grant("support", "orders:read", PermissionEffectEnum.ALLOW, null),
            new Grant("support", "users:read", PermissionEffectEnum.ALLOW, null)));
    private static final ActiveGrant ACTIVE = new ActiveGrant(
            UserGrantSamples.grant().build(),
            OAuthClientSamples.webApp().scopes(Set.of("openid", "roles", "orders:read", "orders:delete")).build(),
            ANA,
            ACCESS);

    static Stream<Arguments> scopes() {
        return Stream.of(
                argumentSet("the application may have them and the user has the permissions",
                        Set.of("orders:read", "openid"), Set.of("openid", "orders:read")),
                argumentSet("the user lost a permission",
                        Set.of("openid", "orders:delete"), Set.of("openid")),
                argumentSet("an operator took one from the application",
                        Set.of("roles", "users:read", "email"), Set.of("roles")),
                argumentSet("there are none", Set.of(), Set.of()));
    }

    @ParameterizedTest
    @MethodSource("scopes")
    @DisplayName("allows no more than the application and the user may do now, when")
    void allowed(Set<String> wanted, Set<String> allowed) {
        assertThat(ACTIVE.allowedOf(wanted)).isEqualTo(allowed);
    }

    @Test
    @DisplayName("tells about the user what the scopes say")
    void aboutUser() {
        assertThat(ACTIVE.aboutUser(Set.of("openid", "roles")))
                .isEqualTo(Map.of("sub", ANA.getId().toString(), "roles", List.of("support")));
    }
}
