package org.janus.modules.authorization.gateway;

import jakarta.enterprise.context.Dependent;
import org.janus.modules.authorization.port.in.rolepermission.ICreateRolePermissionUseCase;
import org.janus.modules.authorization.port.in.rolepermission.IExistsRolePermissionByRoleIdAndPermissionIdUseCase;

@Dependent
public record RolePermissionOutboundGateway(
        IExistsRolePermissionByRoleIdAndPermissionIdUseCase existsRolePermissionByRoleIdAndPermissionIdUseCase,
        ICreateRolePermissionUseCase createRolePermissionUseCase
) {
}
