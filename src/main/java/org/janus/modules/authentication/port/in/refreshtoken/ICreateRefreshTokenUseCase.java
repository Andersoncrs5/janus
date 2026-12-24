package org.janus.modules.authentication.port.in.refreshtoken;

import org.janus.modules.authentication.application.dto.refreshtoken.CreateRefreshTokenDTO;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.shared.domain.result.Result;

public interface ICreateRefreshTokenUseCase {
    Result<RefreshTokenEntity> execute(CreateRefreshTokenDTO dto);
}
