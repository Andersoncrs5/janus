package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.in.user.IAdministerUsersUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.OperatorLimits;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class AdministerUsersUseCase implements IAdministerUsersUseCase {

    private final OperatorLimits limits;
    private final ISetPasswordUseCase setPassword;

    @Override
    @ResultTransaction
    public Result<Void> setPassword(UUID userId, String password, UUID operatorId) {
        if (userId.equals(operatorId)) {
            return Result.forbidden("Change your own password with the current one");
        }
        return limits.checkUser(userId, operatorId).flatMap(allowed -> setPassword.execute(userId, password));
    }
}
