package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.CompleteLoginDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.ICompleteLoginUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.mfa.port.in.factor.IVerifySecondFactorUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

import java.util.Set;

@ApplicationScoped
@RequiredArgsConstructor
public class CompleteLoginUseCase implements ICompleteLoginUseCase {

    private static final Set<AuthenticationMethod> METHODS =
            Set.of(AuthenticationMethod.PASSWORD, AuthenticationMethod.ONE_TIME_CODE);

    private final LoginChallenges challenges;
    private final IFindUserByIdUseCase findUserById;
    private final IVerifySecondFactorUseCase secondFactor;
    private final IOpenSessionUseCase openSession;
    private final LoginJournal journal;

    /**
     * It is not one transaction, because a failure must not undo the record of the attempt.
     */
    @Override
    public Result<TokenResponse> execute(CompleteLoginDTO dto, ClientInfo client) {
        return challenges.userOf(dto.mfaToken())
                .map(userId -> findUserById.execute(userId).getData())
                .map(user -> complete(user, dto, client))
                .orElseGet(CompleteLoginUseCase::startAgain);
    }

    private Result<TokenResponse> complete(UserEntity user, CompleteLoginDTO dto, ClientInfo client) {
        Result<Void> code = secondFactor.execute(user.getId(), dto.code());
        if (code.isSuccess() && !challenges.finish(dto.mfaToken())) {
            return startAgain();
        }
        Result<TokenResponse> session = code.flatMap(right -> openSession.execute(user, client, METHODS));
        if (session.isSuccess()) {
            journal.succeeded(user.getEmail(), user.getId(), client);
        } else {
            journal.failed(user.getEmail(), user.getId(), client, session.getCode());
        }
        return session;
    }

    private static Result<TokenResponse> startAgain() {
        return Result.<TokenResponse>unauthorized("The login took too long or was already completed. Start again")
                .withCode("invalid_mfa_token");
    }
}
