package org.janus.modules.activity.application.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.modules.activity.domain.request.RequestRecordFilter;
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
public class RequestFilterDTO {

    @QueryParam("actorId")
    private @Nullable UUID actorId;

    @QueryParam("credentialId")
    private @Nullable UUID credentialId;

    /**
     * The user in whose place an operator asked for it.
     */
    @QueryParam("actingAs")
    private @Nullable UUID actingAs;

    @Size(max = 10)
    @QueryParam("method")
    private @Nullable String method;

    @Size(max = 512)
    @QueryParam("path")
    private @Nullable String path;

    @QueryParam("path_match")
    @Builder.Default
    private TextMatch pathMatch = TextMatch.EXACT;

    @Min(100)
    @Max(599)
    @QueryParam("status")
    private @Nullable Integer status;

    @Min(100)
    @Max(599)
    @QueryParam("status_min")
    private @Nullable Integer statusMin;

    @Min(100)
    @Max(599)
    @QueryParam("status_max")
    private @Nullable Integer statusMax;

    @PositiveOrZero
    @QueryParam("duration_min")
    private @Nullable Integer durationMin;

    @PositiveOrZero
    @QueryParam("duration_max")
    private @Nullable Integer durationMax;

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

    @Min(1)
    @QueryParam("before")
    private @Nullable Long before;

    @Min(1)
    @Max(PageFilterDTO.MAX_SIZE)
    @QueryParam("size")
    @Builder.Default
    private int size = 20;

    public RequestRecordFilter toFilter() {
        return RequestRecordFilter.builder()
                .actorId(actorId)
                .credentialId(credentialId)
                .actingAs(actingAs)
                .method(method)
                .path(path)
                .pathMatch(pathMatch)
                .status(status)
                .minStatus(statusMin)
                .maxStatus(statusMax)
                .minDuration(durationMin)
                .maxDuration(durationMax)
                .ipAddress(ipAddress)
                .traceId(traceId)
                .from(occurredAtMin)
                .to(occurredAtMax)
                .build();
    }
}
