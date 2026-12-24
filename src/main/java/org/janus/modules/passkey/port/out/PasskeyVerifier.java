package org.janus.modules.passkey.port.out;

import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.passkey.application.dto.passkey.RegistrationCredentialDTO;
import org.janus.modules.passkey.domain.ceremony.PasskeyUse;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;

import java.util.Optional;

/**
 * Decides whether the answer of an authenticator can be trusted, as WebAuthn says.
 */
public interface PasskeyVerifier {

    /**
     * @return the challenge that the browser says that it answers, or nothing when it does not make sense
     */
    Optional<String> challengeOf(String clientData);

    /**
     * @return the new passkey, still without a user and a name, or nothing when the answer cannot be trusted
     */
    Optional<PasskeyEntity> verifyRegistration(String challenge, RegistrationCredentialDTO.Response response);

    /**
     * @return nothing when the answer cannot be trusted
     */
    Optional<PasskeyUse> verifyAuthentication(
            String challenge, PasskeyEntity passkey, AuthenticationCredentialDTO.Response response);
}
