package org.janus.modules.job.domain;

public enum RunStatus {
    RUNNING,
    SUCCEEDED,
    FAILED,

    /**
     * The instance that ran the job is gone, and nobody knows how far it came.
     */
    LOST
}
