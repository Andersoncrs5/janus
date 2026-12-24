package org.janus.modules.authorization.gateway;

import jakarta.enterprise.context.Dependent;
import org.janus.modules.authorization.port.in.userrole.ICreateUserRoleUseCase;
import org.janus.modules.authorization.port.in.userrole.IExistsByUserIdAndRoleIdUseCase;
import org.janus.modules.authorization.port.in.userrole.IFindRolesOnlyNameByUserIdUseCase;

@Dependent
public record UserRoleOutBoundGateway(
        ICreateUserRoleUseCase createUserRoleUseCase,
        IExistsByUserIdAndRoleIdUseCase existsByUserIdAndRoleIdUseCase,
        IFindRolesOnlyNameByUserIdUseCase findRolesOnlyNameByUserId
) {
}
