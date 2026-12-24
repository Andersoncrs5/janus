package org.janus.modules.passkey.application.service.passkey;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.passkey.application.dto.passkey.UserPasskeysDTO;
import org.janus.modules.passkey.port.in.passkey.IAdministerPasskeysUseCase;
import org.janus.modules.passkey.port.in.passkey.IManagePasskeysUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class AdministerPasskeysUseCase implements IAdministerPasskeysUseCase {

    private final IFindUserByIdUseCase findUserById;
    private final OperatorLimits limits;
    private final IManagePasskeysUseCase passkeys;

    @Override
    public Result<UserPasskeysDTO> find(UUID userId) {
        return findUserById.execute(userId).map(user -> passkeys.find(userId));
    }

    @Override
    @ResultTransaction
    public Result<Void> remove(UUID userId, UUID id, Caller operator) {
        return limits.checkUser(userId, operator).flatMap(allowed -> passkeys.remove(userId, id));
    }
}
