package org.janus.modules.job.application.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the runs of a job can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum JobRunColumn implements SortColumn {

    ID("id"),
    JOB("job"),
    TRIGGER("trigger"),
    STATUS("status"),
    STARTED_AT("startedAt"),
    FINISHED_AT("finishedAt");

    private final String value;
}
