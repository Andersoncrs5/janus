package org.janus.modules.authentication.port.in.auth;

import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

public interface ILoginUseCase {

    Result<TokenResponse> execute(LoginUserDTO dto, ClientInfo client);
}
