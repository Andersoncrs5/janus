package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.ChangePasswordDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.IChangePasswordUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ChangePasswordUseCase implements IChangePasswordUseCase {

    private final LoginLimits limits;
    private final IFindUserByIdUseCase findUserById;
    private final IVerifyPasswordUseCase verifyPassword;
    private final ISetPasswordUseCase setPassword;
    private final IOpenSessionUseCase openSession;

    @Override
    public Result<TokenResponse> execute(UUID userId, ChangePasswordDTO dto, ClientInfo client) {
        return findUserById.execute(userId).flatMap(user -> change(user, dto, client));
    }

    /**
     * The current password counts for the limits of the login: who took over a session must not guess it here.
     */
    private Result<TokenResponse> change(UserEntity user, ChangePasswordDTO dto, ClientInfo client) {
        Optional<Duration> wait = limits.attempt(user.getEmail(), client);
        if (wait.isPresent()) {
            return LoginLimits.tooManyAttempts(wait.get());
        }
        if (!verifyPassword.execute(user.getId(), dto.currentPassword())) {
            return Result.<TokenResponse>forbidden("The current password is wrong").withCode("wrong_password");
        }
        limits.succeeded(user.getEmail(), client);
        return setPassword.execute(user.getId(), dto.password())
                .flatMap(changed -> openSession.execute(user, client, Set.of(AuthenticationMethod.PASSWORD)));
    }
}
