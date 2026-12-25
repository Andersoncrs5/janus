package org.janus.modules.audit.domain.record;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

@Getter
@RequiredArgsConstructor
public enum Outcome implements EnumValue {
    SUCCESS("success"),
    /**
     * Somebody did not get what they wanted.
     */
    REFUSED("refused");

    private final String value;
}
