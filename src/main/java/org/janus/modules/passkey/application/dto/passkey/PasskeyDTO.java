package org.janus.modules.passkey.application.dto.passkey;

import org.janus.modules.passkey.domain.entity.PasskeyEntity;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * @param aaguid model of the authenticator, for the pages that show its logo
 * @param synced whether the user has it in more than one device
 */
public record PasskeyDTO(
        UUID id,
        String credentialId,
        String name,
        UUID aaguid,
        Set<String> transports,
        boolean synced,
        OffsetDateTime createdAt,
        OffsetDateTime lastUsedAt
) {
    public static PasskeyDTO of(PasskeyEntity passkey) {
        return new PasskeyDTO(
                passkey.getId(),
                passkey.getCredentialId(),
                passkey.getName(),
                passkey.getAaguid(),
                passkey.getTransports(),
                passkey.isBackedUp(),
                passkey.getCreatedAt(),
                passkey.getLastUsedAt());
    }
}
