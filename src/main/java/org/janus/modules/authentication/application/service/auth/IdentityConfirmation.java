package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
import org.janus.modules.mfa.port.in.factor.IVerifySecondFactorUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.throttle.Throttle;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;

/**
 * Makes sure that who uses a session is the user, before something that they alone may do. The password counts for the
 * limits of the login: who took over a session must not guess it here.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class IdentityConfirmation {

    private final LoginLimits limits;
    private final IVerifyPasswordUseCase verifyPassword;
    private final IVerifySecondFactorUseCase secondFactor;

    /**
     * @param code of the second factor. It may only be missing when the user has none
     * @return how the user proved who they are
     */
    public Result<Set<AuthenticationMethod>> confirm(
            UserEntity user, String password, String code, ClientInfo client) {
        Optional<Duration> wait = limits.attempt(user.getEmail(), client);
        if (wait.isPresent()) {
            return Throttle.refusal(wait.get());
        }
        if (!limits.check(user.getEmail(), client, () -> verifyPassword.execute(user.getId(), password))) {
            return Result.<Set<AuthenticationMethod>>forbidden("The current password is wrong")
                    .withCode("wrong_password");
        }
        limits.succeeded(user.getEmail(), client);
        return secondFactor.isEnabled(user.getId())
                ? confirmCode(user, code)
                : Result.ok(Set.of(AuthenticationMethod.PASSWORD));
    }

    private Result<Set<AuthenticationMethod>> confirmCode(UserEntity user, String code) {
        if (code == null || code.isBlank()) {
            return Result.<Set<AuthenticationMethod>>forbidden("Give a code of the authenticator app too")
                    .withCode("mfa_required");
        }
        return secondFactor.execute(user.getId(), code).flatMap(right ->
                Result.ok(Set.of(AuthenticationMethod.PASSWORD, AuthenticationMethod.ONE_TIME_CODE)));
    }
}
