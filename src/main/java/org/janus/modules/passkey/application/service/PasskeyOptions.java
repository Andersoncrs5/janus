package org.janus.modules.passkey.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.passkey.application.dto.CreationOptionsDTO;
import org.janus.modules.passkey.application.dto.CredentialDescriptorDTO;
import org.janus.modules.passkey.application.dto.RequestOptionsDTO;
import org.janus.modules.passkey.domain.ceremony.PasskeyAlgorithm;
import org.janus.modules.passkey.domain.ceremony.RelyingParty;
import org.janus.modules.passkey.domain.ceremony.UserHandle;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.shared.infrastructure.properties.PasskeyProperties;

import java.util.Arrays;
import java.util.List;

import static java.util.Objects.requireNonNullElse;

/**
 * Tells the browsers which passkeys are good.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class PasskeyOptions {

    private static final String REQUIRED = "required";

    private final RelyingParty relyingParty;
    private final PasskeyProperties properties;

    /**
     * Asks for one that can log in alone, because it knows who the user is and recognizes them.
     *
     * @param existing the ones that the user has, so that the same device does not make another
     */
    public CreationOptionsDTO toCreate(UserEntity user, String challenge, List<PasskeyEntity> existing) {
        return new CreationOptionsDTO(
                new CreationOptionsDTO.Party(relyingParty.id(), relyingParty.name()),
                new CreationOptionsDTO.User(
                        UserHandle.of(user.getId()),
                        user.getEmail(),
                        requireNonNullElse(user.getFullName(), user.getEmail())),
                challenge,
                Arrays.stream(PasskeyAlgorithm.values())
                        .map(algorithm -> new CreationOptionsDTO.Algorithm("public-key", algorithm.getId()))
                        .toList(),
                properties.timeout().toMillis(),
                existing.stream().map(CredentialDescriptorDTO::of).toList(),
                new CreationOptionsDTO.Selection(REQUIRED, true, REQUIRED),
                "none");
    }

    /**
     * @param known the ones that are good, or none when any is
     */
    public RequestOptionsDTO toUse(String challenge, List<PasskeyEntity> known) {
        return new RequestOptionsDTO(
                challenge,
                properties.timeout().toMillis(),
                relyingParty.id(),
                known.stream().map(CredentialDescriptorDTO::of).toList(),
                REQUIRED);
    }
}
