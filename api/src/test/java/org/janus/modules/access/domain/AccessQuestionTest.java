package org.janus.modules.access.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@Tag("unit")
@DisplayName("Question about access")
class AccessQuestionTest {

    private static final Set<String> ROLES = Set.of("support");
    private static final Set<String> PERMISSIONS = Set.of("orders:read", "orders:cancel");

    static Stream<Arguments> questions() {
        return Stream.of(
                argumentSet("yes to who has everything",
                        Set.of("support"), Set.of("orders:read", "orders:cancel"), Match.ALL, true),
                argumentSet("no to who misses a permission",
                        Set.of("support"), Set.of("orders:read", "orders:delete"), Match.ALL, false),
                argumentSet("no to who misses the role",
                        Set.of("admin"), Set.of("orders:read"), Match.ALL, false),
                argumentSet("yes to who has one of them, when one is enough",
                        Set.of("admin"), Set.of("orders:delete", "orders:read"), Match.ANY, true),
                argumentSet("no to who has none of them, when one is enough",
                        Set.of("admin"), Set.of("orders:delete"), Match.ANY, false),
                argumentSet("no to who only has a name like it",
                        Set.of("SUPPORT"), Set.of("orders:*"), Match.ANY, false),
                argumentSet("yes to anybody when it asks for nothing", Set.of(), Set.of(), Match.ANY, true));
    }

    @ParameterizedTest
    @MethodSource("questions")
    @DisplayName("says")
    void answers(Set<String> roles, Set<String> permissions, Match match, boolean allowed) {
        assertThat(new AccessQuestion(roles, permissions, match).ask(ROLES, PERMISSIONS).allowed()).isEqualTo(allowed);
    }

    @Test
    @DisplayName("answers about each role and each permission, in alphabetical order")
    void details() {
        AccessAnswer answer = new AccessQuestion(
                Set.of("support", "admin"), Set.of("orders:read", "orders:delete"), Match.ALL).ask(ROLES, PERMISSIONS);

        assertThat(answer.roles()).containsExactly(entry("admin", false), entry("support", true));
        assertThat(answer.permissions()).containsExactly(entry("orders:delete", false), entry("orders:read", true));
    }

    @Test
    @DisplayName("needs everything when it does not say otherwise")
    void defaults() {
        assertThat(new AccessQuestion(null, null, null))
                .isEqualTo(new AccessQuestion(Set.of(), Set.of(), Match.ALL));
    }

    static Stream<Arguments> refusals() {
        return Stream.of(
                arguments(Set.of("support"), Set.of("orders:delete"), Match.ALL, "the permission orders:delete"),
                arguments(Set.of("admin"), Set.of("orders:delete", "orders:close"), Match.ALL,
                        "the role admin, the permission orders:close and the permission orders:delete"),
                arguments(Set.of("admin", "owner"), Set.of(), Match.ANY, "the role admin or the role owner"));
    }

    @ParameterizedTest(name = "{3}")
    @MethodSource("refusals")
    @DisplayName("tells what is missing:")
    void missing(Set<String> roles, Set<String> permissions, Match match, String missing) {
        assertThat(new AccessQuestion(roles, permissions, match).ask(ROLES, PERMISSIONS).missing()).isEqualTo(missing);
    }
}
