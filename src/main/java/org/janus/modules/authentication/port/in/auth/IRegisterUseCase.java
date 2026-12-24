package org.janus.modules.authentication.port.in.auth;

import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.shared.domain.result.Result;

public interface IRegisterUseCase {
    Result<TokenResponse> execute(CreateUserDTO dto, String ipAddress, String userAgent);
}
