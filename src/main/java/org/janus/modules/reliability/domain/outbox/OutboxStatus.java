package org.janus.modules.reliability.domain.outbox;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

@Getter
@RequiredArgsConstructor
public enum OutboxStatus implements EnumValue {

    /**
     * Kafka did not confirm it yet.
     */
    WAITING("waiting"),

    /**
     * Kafka has it.
     */
    SENT("sent"),

    /**
     * Kafka never takes it, or nobody can read it. It is a dead letter, and an operator decides.
     */
    REFUSED("refused");

    private final String value;
}
