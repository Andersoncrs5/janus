package org.janus.modules.access.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.access.application.dto.UserAccessDTO;
import org.janus.modules.access.port.in.IFindUserAccessUseCase;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class FindUserAccessUseCase implements IFindUserAccessUseCase {

    private final IFindUserByIdUseCase findUser;
    private final IResolveUserAccessUseCase resolveAccess;

    @Override
    public Result<UserAccessDTO> execute(UUID userId) {
        return findUser.execute(userId).map(user -> UserAccessDTO.of(userId, user.getIsActive(),
                user.getIsActive() ? resolveAccess.execute(userId) : UserAccess.NONE));
    }
}
