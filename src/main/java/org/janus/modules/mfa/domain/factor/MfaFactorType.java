package org.janus.modules.mfa.domain.factor;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

@Getter
@RequiredArgsConstructor
public enum MfaFactorType implements EnumValue {

    /**
     * An authenticator app (RFC 6238).
     */
    TOTP("totp");

    private final String value;
}
