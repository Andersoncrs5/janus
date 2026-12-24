package org.janus.modules.authentication.port.in.session;

import org.janus.modules.authentication.application.dto.session.AccessTokenDTO;
import org.janus.modules.authentication.application.dto.session.StepUpDTO;
import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.passkey.application.dto.passkey.RequestOptionsDTO;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

/**
 * Records that the user of a session has just proved again who they are, which sensitive changes ask for. The access
 * token that it gives says so.
 */
public interface IStepUpUseCase {

    Result<AccessTokenDTO> withPassword(UUID userId, UUID sessionId, StepUpDTO dto, ClientInfo client);

    /**
     * @return what the browser needs to know to ask for a passkey of the user
     */
    RequestOptionsDTO passkeyOptions(UUID userId);

    Result<AccessTokenDTO> withPasskey(UUID userId, UUID sessionId, AuthenticationCredentialDTO credential);
}
