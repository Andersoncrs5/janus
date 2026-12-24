package org.janus.modules.authorization.gateway;

import org.janus.modules.authorization.port.in.role.ICreateRoleUseCase;
import org.janus.modules.authorization.port.in.role.IExistsRoleByNameUseCase;
import org.janus.modules.authorization.port.in.role.IFindRoleByNameUseCase;
import jakarta.enterprise.context.Dependent;

@Dependent
public record RoleOutboundGateway(
        IExistsRoleByNameUseCase existsRoleByNameUseCase,
        ICreateRoleUseCase createRoleUseCase,
        IFindRoleByNameUseCase findRoleByNameUseCase
) {
}
