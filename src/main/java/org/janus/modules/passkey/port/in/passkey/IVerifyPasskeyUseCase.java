package org.janus.modules.passkey.port.in.passkey;

import jakarta.annotation.Nullable;
import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.passkey.application.dto.passkey.RequestOptionsDTO;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

/**
 * Recognizes users by their passkeys.
 */
public interface IVerifyPasskeyUseCase {

    /**
     * @param userId who has to answer, or null when anybody can
     * @return what the browser needs to know to ask for a passkey
     */
    RequestOptionsDTO options(@Nullable UUID userId);

    /**
     * @param userId the same of the options
     * @return whose passkey it is
     */
    Result<UUID> execute(@Nullable UUID userId, AuthenticationCredentialDTO credential);
}
