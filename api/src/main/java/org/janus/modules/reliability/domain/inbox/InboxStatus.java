package org.janus.modules.reliability.domain.inbox;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

@Getter
@RequiredArgsConstructor
public enum InboxStatus implements EnumValue {

    /**
     * Something was wrong with Janus, which tries again later.
     */
    WAITING("waiting"),

    /**
     * Janus did what the message asked for.
     */
    COMPLETED("completed"),

    /**
     * Janus did nothing, and an operator may still decide otherwise.
     */
    REFUSED("refused");

    private final String value;
}
