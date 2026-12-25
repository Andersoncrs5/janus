package org.janus.modules.job.domain.event;

import org.janus.shared.domain.event.InternalEvent;

import java.util.UUID;

/**
 * @param reason for operators
 */
public record JobFailed(String job, UUID runId, String reason) implements InternalEvent {

    @Override
    public String type() {
        return "job.failed";
    }

    @Override
    public String subject() {
        return job;
    }
}
