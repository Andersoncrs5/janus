package org.janus.modules.job.application.dto;

import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.filter.SortableBy;
import org.janus.shared.domain.filter.TextMatch;
import org.jspecify.annotations.Nullable;

/**
 * For the runs of all jobs.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(JobRunColumn.class)
public class JobHistoryFilterDTO extends JobRunFilterDTO {

    @Size(max = 100)
    @QueryParam("job")
    private @Nullable String job;

    @QueryParam("job_match")
    @Builder.Default
    private TextMatch jobMatch = TextMatch.EXACT;
}
