package org.janus.modules.passkey.application.dto.passkey;

import java.util.List;

/**
 * What a page gives to {@code PublicKeyCredential.parseRequestOptionsFromJSON()}, with the names of WebAuthn.
 *
 * @param allowCredentials when there is none, the authenticators show the passkeys that they have for this site
 */
public record RequestOptionsDTO(
        String challenge,
        long timeout,
        String rpId,
        List<CredentialDescriptorDTO> allowCredentials,
        String userVerification
) {
}
