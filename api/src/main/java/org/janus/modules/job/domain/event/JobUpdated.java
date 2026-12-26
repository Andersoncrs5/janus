package org.janus.modules.job.domain.event;

import jakarta.annotation.Nullable;
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.event.InternalEvent;

import java.util.List;

/**
 * An operator changed when a job runs, or whether it does.
 */
public record JobUpdated(String job, @Nullable String cron, boolean isEnabled, List<FieldChange> changes)
        implements InternalEvent {

    @Override
    public String type() {
        return "job.updated";
    }

    @Override
    public String subject() {
        return job;
    }
}
