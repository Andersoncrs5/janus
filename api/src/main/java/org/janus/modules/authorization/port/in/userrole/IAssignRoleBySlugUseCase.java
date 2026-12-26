package org.janus.modules.authorization.port.in.userrole;

import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IAssignRoleBySlugUseCase {

    /**
     * Assigns a role on behalf of the application, not of an operator. A user who already has it keeps it.
     */
    Result<Void> execute(UUID userId, String roleSlug);
}
