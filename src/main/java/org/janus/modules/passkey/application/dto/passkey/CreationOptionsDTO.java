package org.janus.modules.passkey.application.dto.passkey;

import java.util.List;

/**
 * What a page gives to {@code PublicKeyCredential.parseCreationOptionsFromJSON()}, with the names of WebAuthn.
 */
public record CreationOptionsDTO(
        Party rp,
        User user,
        String challenge,
        List<Algorithm> pubKeyCredParams,
        long timeout,
        List<CredentialDescriptorDTO> excludeCredentials,
        Selection authenticatorSelection,
        String attestation
) {
    public record Party(String id, String name) {
    }

    public record User(String id, String name, String displayName) {
    }

    public record Algorithm(String type, int alg) {
    }

    public record Selection(String residentKey, boolean requireResidentKey, String userVerification) {
    }
}
