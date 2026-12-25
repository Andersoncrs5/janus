package org.janus.modules.authorization.domain.event;

import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@Tag("unit")
@DisplayName("Events of roles and permissions")
class AuthorizationEventsTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID ROLE = UUID.randomUUID();
    private static final UUID PERMISSION = UUID.randomUUID();
    private static final UUID GROUP = UUID.randomUUID();

    static Stream<Arguments> events() {
        return Stream.of(
                arguments(new RoleChanged(ROLE, Change.CREATED), "role.created", ROLE),
                arguments(new PermissionChanged(PERMISSION, Change.UPDATED), "permission.updated", PERMISSION),
                arguments(new RolePermissionChanged(ROLE, PERMISSION, Change.DELETED), "role-permission.deleted", ROLE),
                arguments(new UserRoleChanged(USER, ROLE, Change.CREATED), "user-role.created", USER),
                arguments(new GroupChanged(GROUP, Change.DELETED), "group.deleted", GROUP),
                arguments(new GroupRoleGiven(GROUP, ROLE), "group.role-given", GROUP),
                arguments(new GroupRoleTaken(GROUP, ROLE), "group.role-taken", GROUP),
                arguments(new GroupMemberChanged(USER, GROUP, Change.CREATED), "group-member.created", USER));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("events")
    @DisplayName("have a name that other systems rely on, and say what they are about")
    void names(DomainEvent event, String type, UUID subject) {
        assertThat(event)
                .returns(type, DomainEvent::type)
                .returns(subject.toString(), DomainEvent::subject);
    }
}
