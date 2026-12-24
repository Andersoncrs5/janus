package org.janus.modules.identity.gateway;

import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.modules.identity.port.in.user.IExistsUserByEmailUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByEmailUseCase;
import jakarta.enterprise.context.Dependent;

@Dependent
public record UserOutboundGateway(
        ICreateUserUseCase createUserUseCase,
        IExistsUserByEmailUseCase existsUserByEmailUseCase,
        IFindUserByEmailUseCase findUserByEmailUseCase
) {

}
