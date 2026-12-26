package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.CompleteLoginDTO;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.domain.session.WaitingLogin;
import org.janus.modules.authentication.port.in.auth.ICompleteLoginUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.device.port.in.ITrustDeviceUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.mfa.port.in.IVerifySecondFactorUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

import java.util.Optional;
import java.util.Set;

@ApplicationScoped
@RequiredArgsConstructor
public class CompleteLoginUseCase implements ICompleteLoginUseCase {

    private final LoginChallenges challenges;
    private final IFindUserByIdUseCase findUserById;
    private final IVerifySecondFactorUseCase secondFactor;
    private final IOpenSessionUseCase openSession;
    private final ITrustDeviceUseCase devices;
    private final LoginJournal journal;

    /**
     * It is not one transaction, because a failure must not undo the record of the attempt.
     */
    @Override
    public Result<OpenedSession> execute(CompleteLoginDTO dto, ClientInfo client) {
        return challenges.find(dto.mfaToken())
                .flatMap(login -> Optional.ofNullable(findUserById.execute(login.userId()).getData())
                        .map(user -> complete(login, user, dto, client)))
                .orElseGet(CompleteLoginUseCase::startAgain);
    }

    private Result<OpenedSession> complete(
            WaitingLogin login, UserEntity user, CompleteLoginDTO dto, ClientInfo client) {
        Result<Void> code = secondFactor.execute(user.getId(), dto.code());
        if (code.isSuccess() && !challenges.finish(dto.mfaToken())) {
            return startAgain();
        }
        Result<OpenedSession> session = code.flatMap(_ -> openSession.execute(
                user, client, Set.of(login.firstFactor(), AuthenticationMethod.ONE_TIME_CODE)));
        journal.record(user, client, session);
        if (session.isSuccess() && Boolean.TRUE.equals(dto.trustDevice())) {
            // Where nobody may trust a device it is only a login
            devices.trust(user.getId(), session.getData().session().getDeviceId(), true);
        }
        return session;
    }

    private static Result<OpenedSession> startAgain() {
        return Result.<OpenedSession>unauthorized("The login took too long or was already completed. Start again")
                .withCode("invalid_mfa_token");
    }
}
