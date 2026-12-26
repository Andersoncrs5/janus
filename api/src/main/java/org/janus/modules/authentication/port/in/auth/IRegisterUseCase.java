package org.janus.modules.authentication.port.in.auth;

import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

public interface IRegisterUseCase {

    /**
     * @return whether people may create their own accounts
     */
    boolean isOpen();


    Result<LoginOutcome> execute(CreateUserDTO dto, ClientInfo client);
}
