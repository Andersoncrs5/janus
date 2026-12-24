package org.janus.modules.mfa.application.dto.factor;

import java.time.OffsetDateTime;

public record SecondFactorDTO(
        boolean enabled,
        String friendlyName,
        OffsetDateTime enabledAt,
        long recoveryCodesLeft
) {
    public static final SecondFactorDTO NONE = new SecondFactorDTO(false, null, null, 0);
}
