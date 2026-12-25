package org.janus.modules.reliability.application.dto.outbox;

import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.modules.reliability.domain.outbox.OutboxStatus;
import org.janus.shared.domain.filter.PageFilterDTO;
import org.janus.shared.domain.filter.SortableBy;
import org.janus.shared.domain.filter.TextMatch;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(OutboxColumn.class)
public class OutboxFilterDTO extends PageFilterDTO {

    @Size(max = 249)
    @QueryParam("topic")
    private @Nullable String topic;

    @QueryParam("topic_match")
    @Builder.Default
    private TextMatch topicMatch = TextMatch.EXACT;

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

    @QueryParam("status")
    private @Nullable OutboxStatus status;

    @QueryParam("occurredAt_min")
    private @Nullable OffsetDateTime occurredAtMin;

    @QueryParam("occurredAt_max")
    private @Nullable OffsetDateTime occurredAtMax;

    @QueryParam("settledAt_min")
    private @Nullable OffsetDateTime settledAtMin;

    @QueryParam("settledAt_max")
    private @Nullable OffsetDateTime settledAtMax;
}
