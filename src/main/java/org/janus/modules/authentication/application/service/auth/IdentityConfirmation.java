package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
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

    /**
     * @return how the user proved who they are
     */
    public Result<Set<AuthenticationMethod>> confirm(UserEntity user, String password, ClientInfo client) {
        Optional<Duration> wait = limits.attempt(user.getEmail(), client);
        if (wait.isPresent()) {
            return Throttle.refusal(wait.get());
        }
        if (!verifyPassword.execute(user.getId(), password)) {
            return Result.<Set<AuthenticationMethod>>forbidden("The current password is wrong")
                    .withCode("wrong_password");
        }
        limits.succeeded(user.getEmail(), client);
        return Result.ok(Set.of(AuthenticationMethod.PASSWORD));
    }
}
