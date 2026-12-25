package org.janus.modules.authorization.adapter.in.event;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.port.in.group.IManageGroupMembersUseCase;
import org.janus.modules.authorization.port.in.userrole.IAssignRoleBySlugUseCase;
import org.janus.modules.identity.domain.event.UserCreated;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.RegistrationProperties;

/**
 * What the module does when something happens to a user. It runs in the transaction of who caused it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class IdentityEvents {

    private final RegistrationProperties properties;
    private final IAssignRoleBySlugUseCase assignRole;
    private final IManageGroupMembersUseCase groupMembers;

    void giveDefaultRole(@Observes UserCreated event) {
        properties.defaultRole().ifPresent(slug -> {
            Result<Void> assigned = assignRole.execute(event.userId(), slug);
            if (assigned.isFailure()) {
                throw new IllegalStateException(
                        "Could not give the default role to a user: " + assigned.getError());
            }
        });
    }

    void leaveGroups(@Observes UserDeleted event) {
        groupMembers.removeFromAll(event.userId());
    }
}
