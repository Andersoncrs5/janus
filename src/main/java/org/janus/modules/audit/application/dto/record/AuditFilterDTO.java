package org.janus.modules.audit.application.dto.record;

import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.shared.domain.filter.ConsistentFilter;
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
public class AuditFilterDTO {

    @Size(max = 100)
    @QueryParam("event")
    private @Nullable String event;

    @QueryParam("event_match")
    @Builder.Default
    private TextMatch eventMatch = TextMatch.EXACT;

    @QueryParam("outcome")
    private @Nullable Outcome outcome;

    @QueryParam("actorId")
    private @Nullable UUID actorId;

    /**
     * The user in whose place an operator did it.
     */
    @QueryParam("actingAs")
    private @Nullable UUID actingAs;

    @Size(max = 255)
    @QueryParam("subject")
    private @Nullable String subject;

    @QueryParam("subject_match")
    @Builder.Default
    private TextMatch subjectMatch = TextMatch.EXACT;

    @Size(max = 45)
    @QueryParam("ipAddress")
    private @Nullable String ipAddress;

    @Size(max = 32)
    @QueryParam("traceId")
    private @Nullable String traceId;

    @QueryParam("occurredAt_min")
    private @Nullable OffsetDateTime occurredAtMin;

    @QueryParam("occurredAt_max")
    private @Nullable OffsetDateTime occurredAtMax;

    public AuditFilter toFilter() {
        return AuditFilter.builder()
                .event(event)
                .eventMatch(eventMatch)
                .outcome(outcome)
                .actorId(actorId)
                .actingAs(actingAs)
                .subject(subject)
                .subjectMatch(subjectMatch)
                .ipAddress(ipAddress)
                .traceId(traceId)
                .from(occurredAtMin)
                .to(occurredAtMax)
                .build();
    }
}
