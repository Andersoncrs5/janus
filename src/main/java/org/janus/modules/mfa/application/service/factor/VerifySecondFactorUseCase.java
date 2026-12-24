package org.janus.modules.mfa.application.service.factor;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.port.in.factor.IVerifySecondFactorUseCase;
import org.janus.modules.mfa.port.out.MfaFactorRepository;
import org.janus.shared.domain.result.Result;

import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class VerifySecondFactorUseCase implements IVerifySecondFactorUseCase {

    private final MfaFactorRepository factors;
    private final SecondFactorCodes codes;

    @Override
    public boolean isEnabled(UUID userId) {
        return find(userId).isPresent();
    }

    @Override
    public Result<Void> execute(UUID userId, String code) {
        return find(userId)
                .map(factor -> codes.check(factor, code))
                .orElseGet(() -> Result.<Void>conflict("There is no authenticator app").withCode("mfa_not_enabled"));
    }

    private Optional<MfaFactorEntity> find(UUID userId) {
        return factors.findByUserId(userId).filter(MfaFactorEntity::isEnabled);
    }
}
