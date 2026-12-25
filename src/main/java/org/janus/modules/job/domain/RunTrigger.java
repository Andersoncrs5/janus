package org.janus.modules.job.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

@Getter
@RequiredArgsConstructor
public enum RunTrigger implements EnumValue {

    /**
     * It was time.
     */
    SCHEDULE("schedule"),

    /**
     * It failed some minutes before.
     */
    RETRY("retry"),

    /**
     * Somebody wanted it.
     */
    OPERATOR("operator");

    private final String value;
}
