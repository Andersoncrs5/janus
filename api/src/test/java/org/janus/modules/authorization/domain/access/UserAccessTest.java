package org.janus.modules.authorization.domain.access;

import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.shared.domain.enums.permission.PermissionEffectEnum.ALLOW;
import static org.janus.shared.domain.enums.permission.PermissionEffectEnum.DENY;

@Tag("unit")
@DisplayName("UserAccess")
class UserAccessTest {

    private static Grant grant(String role, String permission, PermissionEffectEnum effect) {
        return new Grant(role, permission, effect, null);
    }

    private static final Set<String> ROLES = Set.of("support", "suspended");

    @Test
    @DisplayName("adds up what every role allows")
    void addsUp() {
        UserAccess access = new UserAccess(ROLES, List.of(
                grant("support", "users:read", ALLOW),
                grant("suspended", "roles:read", ALLOW)));

        assertThat(access.permissions()).containsExactlyInAnyOrder("users:read", "roles:read");
        assertThat(access.can("users:read")).isTrue();
        assertThat(access.can("users:delete")).isFalse();
    }

    @Test
    @DisplayName("a DENY in any role wins over every ALLOW, whatever the order")
    void denyWins() {
        Grant allow = grant("support", "users:read", ALLOW);
        Grant deny = grant("suspended", "users:read", DENY);

        assertThat(new UserAccess(ROLES, List.of(allow, deny)).can("users:read")).isFalse();
        assertThat(new UserAccess(ROLES, List.of(deny, allow)).permissions()).isEmpty();
    }

    @Test
    @DisplayName("a DENY alone never grants the permission")
    void denyAlone() {
        UserAccess access = new UserAccess(ROLES, List.of(grant("suspended", "users:read", DENY)));

        assertThat(access.permissions()).isEmpty();
        assertThat(access.can("users:read")).isFalse();
    }

    @Test
    @DisplayName("only has what it may do in any case: neither what a condition allows, nor what a condition denies")
    void conditions() {
        String condition = "{\"scope\": \"own\"}";
        UserAccess access = new UserAccess(ROLES, List.of(
                new Grant("support", "users:update", ALLOW, condition),
                grant("support", "users:read", ALLOW),
                new Grant("suspended", "users:read", DENY, condition),
                grant("support", "roles:read", ALLOW)));

        assertThat(access.permissions()).containsExactly("roles:read");
    }

    @Test
    @DisplayName("knows the roles by their slug")
    void roles() {
        UserAccess access = new UserAccess(ROLES, List.of());

        assertThat(access.hasRole("support")).isTrue();
        assertThat(access.hasRole("master")).isFalse();
        assertThat(UserAccess.NONE.roles()).isEmpty();
    }
}
