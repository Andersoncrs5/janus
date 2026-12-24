package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.application.dto.loginattempt.CreateLoginAttemptDTO;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.authentication.port.in.auth.ILoginUseCase;
import org.janus.modules.authentication.port.in.loginattempt.ICountFailedLoginAttemptsByIpUseCase;
import org.janus.modules.authentication.port.in.loginattempt.ICountFailedLoginAttemptsByUserIdUseCase;
import org.janus.modules.authentication.port.in.loginattempt.ICreateLoginAttemptUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.IFindUserCredentialsByUserIdUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByEmailUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.PasswordEncoderPort;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.OffsetDateTime;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class LoginUseCase implements ILoginUseCase {

    private static final int MAX_FAILED_ATTEMPTS = 3;
    private static final int LOCKOUT_MINUTES = 15;

    private final IFindUserByEmailUseCase findUserByEmail;
    private final IFindUserCredentialsByUserIdUseCase findCredentials;
    private final PasswordEncoderPort passwordEncoder;
    private final ICreateLoginAttemptUseCase createLoginAttempt;
    private final ICountFailedLoginAttemptsByUserIdUseCase countFailedAttemptsByUserId;
    private final ICountFailedLoginAttemptsByIpUseCase countFailedAttemptsByIp;
    private final IOpenSessionUseCase openSession;

    @Override
    @ResultTransaction
    public Result<TokenResponse> execute(LoginUserDTO dto, ClientInfo client) {
        OffsetDateTime windowStart = OffsetDateTime.now().minusMinutes(LOCKOUT_MINUTES);

        Result<Long> failuresOfAddress = countFailedAttemptsByIp.execute(client.ipAddress(), windowStart);
        if (failuresOfAddress.isSuccess() && failuresOfAddress.getData() >= MAX_FAILED_ATTEMPTS) {
            record(dto, null, client, "IP_TEMPORARILY_BLOCKED");
            return Result.failure("Too many failed attempts from this address. Try again later", 429);
        }

        UserEntity user = findUserByEmail.execute(dto.email()).getData();
        if (user == null) {
            record(dto, null, client, "USER_NOT_FOUND");
            return invalidCredentials();
        }

        if (countFailedAttemptsByUserId.execute(user.getId(), windowStart).getData() >= MAX_FAILED_ATTEMPTS) {
            record(dto, user.getId(), client, "USER_TEMPORARILY_LOCKED");
            return Result.failure("Account temporarily locked. Try again later", 423);
        }

        UserCredentialsEntity credentials = findCredentials.execute(user.getId()).getData();
        if (credentials == null) {
            record(dto, user.getId(), client, "CREDENTIALS_NOT_FOUND");
            return invalidCredentials();
        }
        if (!passwordEncoder.matches(dto.password(), credentials.getPasswordHash())) {
            record(dto, user.getId(), client, "INVALID_PASSWORD");
            return invalidCredentials();
        }

        record(dto, user.getId(), client, null);
        return openSession.execute(user, client);
    }

    private static Result<TokenResponse> invalidCredentials() {
        return Result.unauthorized("Invalid credentials");
    }

    /**
     * @param failure why the attempt failed, {@code null} when it succeeded
     */
    private void record(LoginUserDTO dto, UUID userId, ClientInfo client, String failure) {
        Result<LoginAttemptEntity> attempt = createLoginAttempt.execute(new CreateLoginAttemptDTO(
                dto.email(), client.ipAddress(), client.userAgent(), failure == null, failure), userId);
        if (attempt.isFailure()) {
            throw new IllegalStateException("Could not record the login attempt: " + attempt.getFirstError());
        }
    }
}
