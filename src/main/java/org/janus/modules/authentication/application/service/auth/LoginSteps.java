package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.domain.session.WaitingLogin;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.device.port.in.ITrustDeviceUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.mfa.port.in.IVerifySecondFactorUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

import java.util.Set;

/**
 * What comes after somebody proved who they are, whatever the first factor was.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LoginSteps {

    private final IVerifySecondFactorUseCase secondFactor;
    private final ITrustDeviceUseCase devices;
    private final LoginChallenges challenges;
    private final IOpenSessionUseCase openSession;
    private final LoginJournal journal;

    /**
     * A device that the user trusts is the second thing that they have, so nobody asks for another one. The session does
     * not say that it is worth two factors: what needs them asks for the code.
     * <p>
     * It is not one transaction, because a failure must not undo the record of the attempt.
     */
    public Result<LoginOutcome> afterFirst(AuthenticationMethod method, UserEntity user, ClientInfo client) {
        if (user.getIsActive() && secondFactor.isEnabled(user.getId()) && !devices.isTrusted(user.getId(), client)) {
            journal.needsSecondFactor(user, client);
            return Result.ok(challenges.create(new WaitingLogin(user.getId(), method)));
        }
        Result<OpenedSession> session = openSession.execute(user, client, Set.of(method));
        journal.record(user, client, session);
        return session.flatMap(opened -> Result.ok(new LoginOutcome.Authenticated(opened)));
    }
}
