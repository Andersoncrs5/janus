package org.janus.modules.authentication.port.in.session;

import org.janus.modules.authentication.application.dto.session.AccessTokenDTO;
import org.janus.modules.authentication.application.dto.session.StepUpDTO;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IStepUpUseCase {

    /**
     * Records that the user of a session has just proved again who they are, which sensitive changes ask for.
     *
     * @return an access token that says so
     */
    Result<AccessTokenDTO> execute(UUID userId, UUID sessionId, StepUpDTO dto, ClientInfo client);
}
