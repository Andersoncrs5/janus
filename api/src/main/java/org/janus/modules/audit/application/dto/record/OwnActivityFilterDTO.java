package org.janus.modules.audit.application.dto.record;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.shared.domain.filter.ConsistentFilter;
import org.janus.shared.domain.filter.PageFilterDTO;
import org.janus.shared.domain.filter.TextMatch;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@ConsistentFilter
public class OwnActivityFilterDTO {

    @Size(max = 100)
    @QueryParam("event")
    private @Nullable String event;

    @QueryParam("event_match")
    @Builder.Default
    private TextMatch eventMatch = TextMatch.EXACT;

    @QueryParam("occurredAt_min")
    private @Nullable OffsetDateTime occurredAtMin;

    @QueryParam("occurredAt_max")
    private @Nullable OffsetDateTime occurredAtMax;

    @Min(1)
    @QueryParam("before")
    private @Nullable Long before;

    @Min(1)
    @Max(PageFilterDTO.MAX_SIZE)
    @QueryParam("size")
    @Builder.Default
    private int size = 20;

    public AuditFilter toFilter(UUID me) {
        return AuditFilter.builder()
                .involving(me)
                .event(event)
                .eventMatch(eventMatch)
                .from(occurredAtMin)
                .to(occurredAtMax)
                .build();
    }
}
