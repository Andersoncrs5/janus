package org.janus.modules.bootstrap.gateway;

import jakarta.enterprise.context.Dependent;
import org.janus.modules.authorization.gateway.PermissionOutboundGateway;
import org.janus.modules.authorization.gateway.RoleOutboundGateway;
import org.janus.modules.authorization.gateway.RolePermissionOutboundGateway;
import org.janus.modules.authorization.gateway.UserRoleOutBoundGateway;
import org.janus.modules.authorization.port.in.role.ICreateRoleUseCase;
import org.janus.modules.authorization.port.in.role.IExistsRoleByNameUseCase;
import org.janus.modules.identity.gateway.user.UserOutboundGateway;

@Dependent
public record BootstrapInBoundGateway(
        UserOutboundGateway userOutboundGateway,

        IExistsRoleByNameUseCase existsRoleByNameUseCase,
        ICreateRoleUseCase createRoleUseCase,

        RoleOutboundGateway roleOutboundGateway,

        UserRoleOutBoundGateway userRoleOutBoundGateway,

        PermissionOutboundGateway permissionOutboundGateway,
        RolePermissionOutboundGateway rolePermissionOutboundGateway
) {
}
