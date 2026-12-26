package org.janus.modules.identity.port.in.user;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.result.Result;

public interface IFindUserByEmailUseCase {
    Result<UserEntity> execute(String email);
}
