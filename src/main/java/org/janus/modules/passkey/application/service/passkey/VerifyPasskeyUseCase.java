package org.janus.modules.passkey.application.service.passkey;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.passkey.application.dto.passkey.RequestOptionsDTO;
import org.janus.modules.passkey.domain.ceremony.Ceremony;
import org.janus.modules.passkey.domain.ceremony.UserHandle;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.modules.passkey.port.in.passkey.IVerifyPasskeyUseCase;
import org.janus.modules.passkey.port.out.PasskeyRepository;
import org.janus.modules.passkey.port.out.PasskeyVerifier;
import org.janus.shared.domain.result.Result;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class VerifyPasskeyUseCase implements IVerifyPasskeyUseCase {

    private final PasskeyRepository repository;
    private final PasskeyChallenges challenges;
    private final PasskeyVerifier verifier;
    private final PasskeyOptions options;
    private final Clock clock;

    @Override
    public RequestOptionsDTO options(@Nullable UUID userId) {
        List<PasskeyEntity> known = userId == null ? List.of() : repository.findByUserId(userId);
        return options.toUse(challenges.create(Ceremony.AUTHENTICATION, userId), known);
    }

    /**
     * It is not one transaction, because a refusal must not bring the challenge back.
     */
    @Override
    public Result<UUID> execute(@Nullable UUID userId, AuthenticationCredentialDTO credential) {
        AuthenticationCredentialDTO.Response response = credential.response();
        String challenge = challenges.take(Ceremony.AUTHENTICATION, userId, response.clientDataJSON()).orElse(null);
        if (challenge == null) {
            return refuse("invalid_challenge", "The time to use the passkey ended. Ask for the options again");
        }
        PasskeyEntity passkey = repository.findByCredentialId(credential.id())
                .filter(found -> userId == null || found.getUserId().equals(userId))
                .orElse(null);
        if (passkey == null) {
            return unknown();
        }
        if (!isUserRight(userId, passkey, response.userHandle())) {
            return untrusted();
        }
        return verifier.verifyAuthentication(challenge, passkey, response)
                .map(use -> repository.recordUse(passkey.getId(), use, OffsetDateTime.now(clock))
                        ? Result.ok(passkey.getUserId())
                        : unknown())
                .orElseGet(VerifyPasskeyUseCase::untrusted);
    }

    /**
     * An authenticator may only leave out who the user is when it was asked for the passkeys of one.
     */
    private static boolean isUserRight(@Nullable UUID expected, PasskeyEntity passkey, @Nullable String userHandle) {
        return userHandle == null ? expected != null : userHandle.equals(UserHandle.of(passkey.getUserId()));
    }

    private static Result<UUID> unknown() {
        return refuse("unknown_passkey", "This passkey was removed or is of somebody else");
    }

    private static Result<UUID> untrusted() {
        return refuse("invalid_passkey", "This passkey cannot be trusted");
    }

    private static Result<UUID> refuse(String code, String reason) {
        return Result.<UUID>forbidden(reason).withCode(code);
    }
}
