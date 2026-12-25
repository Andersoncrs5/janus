package org.janus.modules.job.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

@Getter
@RequiredArgsConstructor
public enum RunStatus implements EnumValue {
    RUNNING("running"),
    SUCCEEDED("succeeded"),
    FAILED("failed"),

    /**
     * The instance that ran the job is gone, and nobody knows how far it came.
     */
    LOST("lost");

    private final String value;
}
