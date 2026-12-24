package org.janus.modules.mfa.application.service.factor;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.mfa.port.in.factor.IAdministerSecondFactorsUseCase;
import org.janus.modules.mfa.port.in.factor.IManageSecondFactorUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class AdministerSecondFactorsUseCase implements IAdministerSecondFactorsUseCase {

    private final OperatorLimits limits;
    private final IManageSecondFactorUseCase secondFactor;

    @Override
    @ResultTransaction
    public Result<Void> reset(UUID userId, Caller operator) {
        if (userId.equals(operator.userId())) {
            return Result.forbidden("Remove your own authenticator app as any user does");
        }
        return limits.checkUser(userId, operator).flatMap(allowed -> secondFactor.disable(userId));
    }
}
