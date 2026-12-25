package org.janus.modules.mfa.application.service.factor;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.mfa.application.dto.factor.EnrollDTO;
import org.janus.modules.mfa.application.dto.factor.EnrollmentDTO;
import org.janus.modules.mfa.application.dto.factor.RecoveryCodesDTO;
import org.janus.modules.mfa.application.dto.factor.SecondFactorDTO;
import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.domain.event.RecoveryCodesRenewed;
import org.janus.modules.mfa.domain.event.SecondFactorDisabled;
import org.janus.modules.mfa.domain.factor.MfaFactorType;
import org.janus.modules.mfa.domain.totp.TotpSecret;
import org.janus.modules.mfa.port.in.factor.IManageSecondFactorUseCase;
import org.janus.modules.mfa.port.out.MfaFactorRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.BrandProperties;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageSecondFactorUseCase implements IManageSecondFactorUseCase {

    private static final Map<String, Result<EnrollmentDTO>> ERRORS = Map.of(
            "uk_mfa_factors_active", Result.conflict("Another app is being added at the same time"));

    private final MfaFactorRepository factors;
    private final AuthenticatorSecrets secrets;
    private final SecondFactorCodes codes;
    private final SecondFactorActivation activation;
    private final RecoveryCodes recoveryCodes;
    private final IFindUserByIdUseCase findUserById;
    private final BrandProperties brand;
    private final Event<DomainEvent> events;

    @Override
    public SecondFactorDTO find(UUID userId) {
        return factors.findByUserId(userId)
                .filter(MfaFactorEntity::isEnabled)
                .map(factor -> new SecondFactorDTO(
                        true, factor.getFriendlyName(), factor.getEnabledAt(), recoveryCodes.countLeft(userId)))
                .orElse(SecondFactorDTO.NONE);
    }

    @Override
    @ResultTransaction
    public Result<EnrollmentDTO> enroll(UUID userId, EnrollDTO dto) {
        MfaFactorEntity factor = factors.findByUserIdForUpdate(userId).orElseGet(() ->
                MfaFactorEntity.builder().userId(userId).type(MfaFactorType.TOTP).build());
        if (factor.isEnabled()) {
            return alreadyEnabled();
        }
        factor.setFriendlyName(dto.friendlyName());
        return findUserById.execute(userId).flatMap(user -> guard(() -> Result.ok(store(factor, user)), ERRORS));
    }

    private EnrollmentDTO store(MfaFactorEntity factor, UserEntity user) {
        TotpSecret secret = TotpSecret.generate();
        secrets.store(secret, factor);
        factors.save(factor);
        return new EnrollmentDTO(secret.base32(), secret.uri(brand.name(), user.getEmail()));
    }

    /**
     * It is not one transaction, because a failure must not undo the record of a wrong code. If the secret changes in
     * the meantime, the version of the factor does too, and it is not enabled.
     */
    @Override
    public Result<RecoveryCodesDTO> confirm(UUID userId, String code) {
        MfaFactorEntity factor = factors.findByUserId(userId).orElse(null);
        if (factor == null) {
            return Result.notFound("There is no authenticator app to confirm");
        }
        if (factor.isEnabled()) {
            return alreadyEnabled();
        }
        return codes.check(factor, code)
                .flatMap(right -> Result.ok(new RecoveryCodesDTO(activation.enable(factor))));
    }

    @Override
    @ResultTransaction
    public Result<RecoveryCodesDTO> renewRecoveryCodes(UUID userId) {
        if (factors.findByUserIdForUpdate(userId).filter(MfaFactorEntity::isEnabled).isEmpty()) {
            return Result.<RecoveryCodesDTO>conflict("There is no authenticator app").withCode("mfa_not_enabled");
        }
        List<String> renewed = recoveryCodes.renew(userId);
        events.fire(new RecoveryCodesRenewed(userId));
        return Result.ok(new RecoveryCodesDTO(renewed));
    }

    @Override
    @ResultTransaction
    public Result<Void> disable(UUID userId) {
        if (factors.deleteByUserId(userId) == 0) {
            return Result.notFound("There is no authenticator app");
        }
        recoveryCodes.forget(userId);
        events.fire(new SecondFactorDisabled(userId));
        return Result.ok();
    }

    private static <T> Result<T> alreadyEnabled() {
        return Result.<T>conflict("There is already an authenticator app. Remove it first")
                .withCode("mfa_already_enabled");
    }
}
