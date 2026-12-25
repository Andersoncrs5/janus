package org.janus.modules.job.domain;

import jakarta.annotation.Nullable;

/**
 * @param lastRun {@code null} when the job never ran, or when nobody remembers it
 */
public record JobOverview(JobState job, @Nullable JobRun lastRun) {
}
