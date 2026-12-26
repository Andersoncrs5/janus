package org.janus.modules.job.application.dto;

import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.domain.RunTrigger;
import org.janus.shared.domain.filter.PageFilterDTO;
import org.janus.shared.domain.filter.SortableBy;
import org.janus.shared.domain.filter.TextMatch;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(JobRunColumn.class)
public class JobRunFilterDTO extends PageFilterDTO {

    @QueryParam("status")
    private @Nullable RunStatus status;

    @QueryParam("trigger")
    private @Nullable RunTrigger trigger;

    @QueryParam("startedById")
    private @Nullable UUID startedById;

    @Size(max = 255)
    @QueryParam("instance")
    private @Nullable String instance;

    @QueryParam("instance_match")
    @Builder.Default
    private TextMatch instanceMatch = TextMatch.EXACT;

    @QueryParam("startedAt_min")
    private @Nullable OffsetDateTime startedAtMin;

    @QueryParam("startedAt_max")
    private @Nullable OffsetDateTime startedAtMax;

    @QueryParam("finishedAt_min")
    private @Nullable OffsetDateTime finishedAtMin;

    @QueryParam("finishedAt_max")
    private @Nullable OffsetDateTime finishedAtMax;
}
