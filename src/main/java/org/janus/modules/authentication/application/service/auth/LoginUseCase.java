package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.ILoginUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByEmailUseCase;
import org.janus.modules.mfa.port.in.factor.IVerifySecondFactorUseCase;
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
    private final IVerifySecondFactorUseCase secondFactor;
    private final LoginChallenges challenges;
    private final IOpenSessionUseCase openSession;
    private final LoginJournal journal;

    /**
     * It is not one transaction, because a failure must not undo the record of the attempt.
     */
    @Override
    public Result<LoginOutcome> execute(LoginUserDTO dto, ClientInfo client) {
        String email = dto.email().strip().toLowerCase(Locale.ROOT);
        Optional<Duration> wait = limits.attempt(email, client);
        if (wait.isPresent()) {
            return refuse(email, null, client, Throttle.refusal(wait.get()));
        }
        UserEntity user = findUserByEmail.execute(email).getData();
        UUID userId = user == null ? null : user.getId();
        if (!verifyPassword.execute(userId, dto.password())) {
            return refuse(email, userId, client,
                    Result.unauthorized("Invalid credentials").withCode("invalid_credentials"));
        }
        limits.succeeded(email, client);
        if (user.getIsActive() && secondFactor.isEnabled(userId)) {
            journal.failed(email, userId, client, "mfa_required");
            return Result.ok(challenges.create(userId));
        }
        Result<TokenResponse> session = openSession.execute(user, client, Set.of(AuthenticationMethod.PASSWORD));
        if (session.isFailure()) {
            return refuse(email, userId, client, session);
        }
        journal.succeeded(email, userId, client);
        return Result.ok(new LoginOutcome.Authenticated(session.getData()));
    }

    private Result<LoginOutcome> refuse(String email, UUID userId, ClientInfo client, Result<?> refusal) {
        journal.failed(email, userId, client, refusal.getCode());
        return refusal.asFailure();
    }
}
