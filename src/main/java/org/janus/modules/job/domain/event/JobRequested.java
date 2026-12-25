package org.janus.modules.job.domain.event;

import org.janus.shared.domain.event.InternalEvent;

import java.util.UUID;

/**
 * An operator did not want to wait until it is time for a job.
 */
public record JobRequested(String job, UUID runId) implements InternalEvent {

    @Override
    public String type() {
        return "job.requested";
    }

    @Override
    public String subject() {
        return job;
    }
}
