package org.janus.modules.reliability.application.dto.deadletter;

import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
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
@SortableBy(DeadLetterColumn.class)
public class DeadLetterFilterDTO extends PageFilterDTO {

    @QueryParam("id")
    private @Nullable UUID id;

    @Size(max = 100)
    @QueryParam("queue")
    private @Nullable String queue;

    @Size(max = 150)
    @QueryParam("type")
    private @Nullable String type;

    @QueryParam("type_match")
    @Builder.Default
    private TextMatch typeMatch = TextMatch.EXACT;

    @Size(max = 255)
    @QueryParam("subject")
    private @Nullable String subject;

    @QueryParam("subject_match")
    @Builder.Default
    private TextMatch subjectMatch = TextMatch.EXACT;

    @Size(max = 255)
    @QueryParam("reason")
    private @Nullable String reason;

    @QueryParam("reason_match")
    @Builder.Default
    private TextMatch reasonMatch = TextMatch.CONTAINS;

    @QueryParam("createdAt_min")
    private @Nullable OffsetDateTime createdAtMin;

    @QueryParam("createdAt_max")
    private @Nullable OffsetDateTime createdAtMax;

    @QueryParam("diedAt_min")
    private @Nullable OffsetDateTime diedAtMin;

    @QueryParam("diedAt_max")
    private @Nullable OffsetDateTime diedAtMax;
}
