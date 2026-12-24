package org.janus.modules.passkey.application.dto.passkey;

import org.janus.modules.passkey.domain.entity.PasskeyEntity;

import java.util.Set;

/**
 * A passkey that the browser should look for.
 */
public record CredentialDescriptorDTO(String type, String id, Set<String> transports) {

    public static CredentialDescriptorDTO of(PasskeyEntity passkey) {
        return new CredentialDescriptorDTO("public-key", passkey.getCredentialId(), passkey.getTransports());
    }
}
