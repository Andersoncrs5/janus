package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.ILoginWithPasskeyUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.passkey.application.dto.passkey.RequestOptionsDTO;
import org.janus.modules.passkey.port.in.passkey.IVerifyPasskeyUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

import java.util.Set;
import java.util.UUID;

/**
 * Logs in with a passkey and nothing else: the user has the device, and the device recognized them.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LoginWithPasskeyUseCase implements ILoginWithPasskeyUseCase {

    private final IVerifyPasskeyUseCase passkeys;
    private final IFindUserByIdUseCase findUserById;
    private final IOpenSessionUseCase openSession;
    private final LoginJournal journal;

    @Override
    public RequestOptionsDTO options() {
        return passkeys.options(null);
    }

    /**
     * It is not one transaction, because a failure must not undo the record of the attempt.
     */
    @Override
    public Result<OpenedSession> execute(AuthenticationCredentialDTO credential, ClientInfo client) {
        Result<UUID> owner = passkeys.execute(null, credential);
        if (owner.isFailure()) {
            return refuse(owner.getCode(), owner.getError());
        }
        UserEntity user = findUserById.execute(owner.getData()).getData();
        if (user == null) {
            return refuse("unknown_passkey", "The account of this passkey was deleted");
        }
        Result<OpenedSession> session = openSession.execute(user, client, Set.of(AuthenticationMethod.PASSKEY));
        journal.record(user, client, session);
        return session;
    }

    private Result<OpenedSession> refuse(String code, String reason) {
        journal.refusedPasskey(code);
        return Result.<OpenedSession>unauthorized(reason).withCode(code);
    }
}
