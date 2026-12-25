package org.janus.modules.audit.domain.chain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

/**
 * The places that tell whether records are missing before the first one or after the last one.
 */
@Getter
@RequiredArgsConstructor
public enum ChainEnd implements EnumValue {
    /**
     * The last record that is gone because it was too old.
     */
    FORGOTTEN("forgotten"),
    /**
     * The last record that got a place.
     */
    NEWEST("newest");

    private final String value;
}
