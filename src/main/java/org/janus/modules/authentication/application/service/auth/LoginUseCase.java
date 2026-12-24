package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.ILoginUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByEmailUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.throttle.Throttle;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class LoginUseCase implements ILoginUseCase {

    private final LoginLimits limits;
    private final IFindUserByEmailUseCase findUserByEmail;
    private final IVerifyPasswordUseCase verifyPassword;
    private final IOpenSessionUseCase openSession;
    private final LoginAttemptRepository attempts;

    /**
     * It is not one transaction, because a failure must not undo the record of the attempt.
     */
    @Override
    public Result<TokenResponse> execute(LoginUserDTO dto, ClientInfo client) {
        String email = dto.email().strip().toLowerCase(Locale.ROOT);
        Optional<Duration> wait = limits.attempt(email, client);
        if (wait.isPresent()) {
            return record(email, null, client, Throttle.refusal(wait.get()));
        }

        UserEntity user = findUserByEmail.execute(email).getData();
        UUID userId = user == null ? null : user.getId();
        if (!verifyPassword.execute(userId, dto.password())) {
            return record(email, userId, client,
                    Result.<TokenResponse>unauthorized("Invalid credentials").withCode("invalid_credentials"));
        }

        limits.succeeded(email, client);
        return record(email, userId, client, openSession.execute(user, client, Set.of(AuthenticationMethod.PASSWORD)));
    }

    private Result<TokenResponse> record(
            String email, UUID userId, ClientInfo client, Result<TokenResponse> result) {
        attempts.insert(LoginAttemptEntity.builder()
                .userId(userId)
                .emailAttempted(email)
                .ipAddress(client.ipAddress())
                .userAgent(client.userAgent())
                .success(result.isSuccess())
                .failureReason(result.getCode())
                .build());
        return result;
    }
}
