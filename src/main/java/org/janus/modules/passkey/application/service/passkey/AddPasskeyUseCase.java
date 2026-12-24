package org.janus.modules.passkey.application.service.passkey;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.passkey.application.dto.passkey.AddPasskeyDTO;
import org.janus.modules.passkey.application.dto.passkey.CreationOptionsDTO;
import org.janus.modules.passkey.application.dto.passkey.RegistrationCredentialDTO;
import org.janus.modules.passkey.domain.ceremony.Ceremony;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.modules.passkey.port.in.passkey.IAddPasskeyUseCase;
import org.janus.modules.passkey.port.out.PasskeyRepository;
import org.janus.modules.passkey.port.out.PasskeyVerifier;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.PasskeyProperties;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

/**
 * Adds a passkey to a user. It is not one transaction, because a refusal must not bring the challenge back.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AddPasskeyUseCase implements IAddPasskeyUseCase {

    private static final Map<String, Result<PasskeyEntity>> ERRORS = Map.of("uk_passkeys_credential_id",
            Result.<PasskeyEntity>conflict("This passkey was already added").withCode("passkey_exists"));

    private final PasskeyRepository repository;
    private final PasskeyChallenges challenges;
    private final PasskeyVerifier verifier;
    private final PasskeyOptions options;
    private final AuthenticatorNames names;
    private final IFindUserByIdUseCase findUserById;
    private final PasskeyProperties properties;

    @Override
    public Result<CreationOptionsDTO> options(UUID userId) {
        List<PasskeyEntity> existing = repository.findByUserId(userId);
        if (existing.size() >= properties.maxPerUser()) {
            return tooMany();
        }
        return findUserById.execute(userId).flatMap(user -> Result.ok(
                options.toCreate(user, challenges.create(Ceremony.REGISTRATION, userId), existing)));
    }

    @Override
    public Result<PasskeyEntity> add(UUID userId, AddPasskeyDTO dto) {
        if (repository.findByUserId(userId).size() >= properties.maxPerUser()) {
            return tooMany();
        }
        RegistrationCredentialDTO.Response response = dto.credential().response();
        String challenge = challenges.take(Ceremony.REGISTRATION, userId, response.clientDataJSON()).orElse(null);
        if (challenge == null) {
            return Result.<PasskeyEntity>badRequest("The time to add the passkey ended. Ask for the options again")
                    .withCode("invalid_challenge");
        }
        PasskeyEntity passkey = verifier.verifyRegistration(challenge, response).orElse(null);
        if (passkey == null) {
            return Result.<PasskeyEntity>badRequest("This passkey cannot be trusted").withCode("invalid_passkey");
        }
        passkey.setUserId(userId);
        passkey.setName(dto.name() == null ? names.nameOf(passkey.getAaguid()) : dto.name().strip());
        return guard(() -> Result.created(repository.insert(passkey)), ERRORS);
    }

    private <T> Result<T> tooMany() {
        return Result.<T>conflict("A user can have " + properties.maxPerUser() + " passkeys. Remove one first")
                .withCode("too_many_passkeys");
    }
}
