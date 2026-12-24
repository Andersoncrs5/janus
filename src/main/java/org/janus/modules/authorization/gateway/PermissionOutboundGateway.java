package org.janus.modules.authorization.gateway;

import jakarta.enterprise.context.Dependent;
import org.janus.modules.authorization.port.in.permission.ICreatePermissionUseCase;
import org.janus.modules.authorization.port.in.permission.IExistsPermissionByNameUseCase;
import org.janus.modules.authorization.port.in.permission.IFindPermissionByNameUseCase;

@Dependent
public record PermissionOutboundGateway(
        IExistsPermissionByNameUseCase existsPermissionByNameUseCase,
        ICreatePermissionUseCase createPermissionUseCase,
        IFindPermissionByNameUseCase findPermissionByNameUseCase
) {
}
