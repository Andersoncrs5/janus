package org.janus.modules.authentication.port.in.session;

import org.janus.modules.authentication.application.dto.impersonation.ImpersonationDTO;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

public interface IImpersonateUserUseCase {

    /**
     * Lets an operator act as a user for a short time.
     *
     * @param operator somebody who logged in, not a program
     * @param reason   why, in words of the operator. The user reads it
     */
    Result<ImpersonationDTO> execute(UUID userId, String reason, Caller operator, ClientInfo client);
}
