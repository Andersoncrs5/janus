package org.janus.modules.identity.port.in.user;

import org.janus.modules.identity.application.dto.user.UserFilterDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;

public interface IFindAllUsersUseCase {
    Result<Page<UserEntity>> execute(UserFilterDTO filter);
}
