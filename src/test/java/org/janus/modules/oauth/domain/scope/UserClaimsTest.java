package org.janus.modules.oauth.domain.scope;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("What an application may know about a user")
class UserClaimsTest {

    private static final UserEntity ANA = UserEntity.builder()
            .id(UUID.randomUUID())
            .fullName("Ana Souza")
            .username("ana")
            .email("ana@example.org")
            .isEmailVerified(true)
            .build();

    static Stream<Arguments> scopes() {
        return Stream.of(
                argumentSet("only who it is", Set.of("openid"), Map.of()),
                argumentSet("the name", Set.of("openid", "profile"),
                        Map.of("name", "Ana Souza", "preferred_username", "ana")),
                argumentSet("the address", Set.of("openid", "email"),
                        Map.of("email", "ana@example.org", "email_verified", true)),
                argumentSet("the roles", Set.of("openid", "roles"), Map.of("roles", List.of("admin", "support"))));
    }

    @ParameterizedTest
    @MethodSource("scopes")
    @DisplayName("is what the scopes say:")
    void claims(Set<String> scopes, Map<String, Object> more) {
        Map<String, Object> expected = new HashMap<>(more);
        expected.put("sub", ANA.getId().toString());

        assertThat(UserClaims.of(ANA, Set.of("support", "admin"), scopes)).isEqualTo(expected);
    }

    @Test
    @DisplayName("leaves out what nobody knows")
    void unknown() {
        UserEntity user = UserEntity.builder().id(ANA.getId()).fullName("Ana").build();

        assertThat(UserClaims.of(user, Set.of(), Set.of("profile"))).containsOnlyKeys("sub", "name");
    }
}
