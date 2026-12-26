package org.janus.modules.authorization.adapter.in.event;

import org.janus.modules.authorization.port.in.group.IManageGroupMembersUseCase;
import org.janus.modules.authorization.port.in.userrole.IAssignRoleBySlugUseCase;
import org.janus.modules.identity.domain.event.UserCreated;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.RegistrationProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Events of identity in authorization")
class IdentityEventsTest {

    private static final UserCreated EVENT = new UserCreated(UUID.randomUUID());

    @Mock
    RegistrationProperties properties;

    @Mock
    IAssignRoleBySlugUseCase assignRole;

    @Mock
    IManageGroupMembersUseCase groupMembers;

    @InjectMocks
    IdentityEvents events;

    @Test
    @DisplayName("give the default role to a new user")
    void givesDefaultRole() {
        when(properties.defaultRole()).thenReturn(Optional.of("member"));
        when(assignRole.execute(EVENT.userId(), "member")).thenReturn(Result.ok());

        events.giveDefaultRole(EVENT);

        verify(assignRole).execute(EVENT.userId(), "member");
    }

    @Test
    @DisplayName("give no role when none is configured")
    void withoutDefaultRole() {
        when(properties.defaultRole()).thenReturn(Optional.empty());

        events.giveDefaultRole(EVENT);

        verifyNoInteractions(assignRole);
    }

    @Test
    @DisplayName("do not let a user be created without the configured role")
    void missingRole() {
        when(properties.defaultRole()).thenReturn(Optional.of("member"));
        when(assignRole.execute(EVENT.userId(), "member"))
                .thenReturn(Result.notFound("The role 'member' does not exist"));

        assertThatThrownBy(() -> events.giveDefaultRole(EVENT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Could not give the default role to a user: The role 'member' does not exist");
    }

    @Test
    @DisplayName("take a user who is gone out of the groups")
    void leavesGroups() {
        events.leaveGroups(new UserDeleted(EVENT.userId()));

        verify(groupMembers).removeFromAll(EVENT.userId());
        verifyNoInteractions(assignRole);
    }
}
