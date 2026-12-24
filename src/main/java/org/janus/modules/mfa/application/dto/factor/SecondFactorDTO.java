package org.janus.modules.mfa.application.dto.factor;

import org.janus.modules.mfa.domain.entity.MfaFactorEntity;

import java.time.OffsetDateTime;

public record SecondFactorDTO(boolean enabled, String friendlyName, OffsetDateTime enabledAt) {

    public static final SecondFactorDTO NONE = new SecondFactorDTO(false, null, null);

    public static SecondFactorDTO of(MfaFactorEntity factor) {
        return factor.isEnabled()
                ? new SecondFactorDTO(true, factor.getFriendlyName(), factor.getEnabledAt())
                : NONE;
    }
}
