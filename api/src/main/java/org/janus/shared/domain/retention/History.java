package org.janus.shared.domain.retention;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

/**
 * What Janus remembers of the past. Operators choose for how long it does, and whether it ever forgets.
 */
@Getter
@RequiredArgsConstructor
public enum History implements EnumValue {

    /**
     * Who logged in, when and from where: the sessions, after they end, the API keys and the attempts.
     */
    ACCESS_RECORDS("access-records", true),
    /**
     * What happened, and who did it.
     */
    AUDIT_LOG("audit-log", true),
    /**
     * Who asked for what.
     */
    REQUEST_LOG("request-log", true),
    /**
     * When each job ran, and what it did.
     */
    JOB_RUNS("job-runs", false),
    /**
     * Which commands came through Kafka. None of these is done twice.
     */
    INBOX("inbox", false),
    /**
     * Which events went to Kafka.
     */
    OUTBOX("outbox", false),
    /**
     * What could not be delivered, and waits for an operator.
     */
    DEAD_LETTERS("dead-letters", false);

    private final String value;

    /**
     * Whether it answers who did what. The law wants that to stay for a while.
     */
    private final boolean isLog;
}
