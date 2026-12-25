package org.janus.shared.domain.base;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class FilterBaseDTO {

    public static final int MAX_SIZE = 100;

    @QueryParam("id")
    private UUID id;

    @QueryParam("versionMin")
    private Long versionMin;

    @QueryParam("versionMax")
    private Long versionMax;

    @QueryParam("createdAtMin")
    private OffsetDateTime createdAtMin;

    @QueryParam("createdAtMax")
    private OffsetDateTime createdAtMax;

    @QueryParam("updatedAtMin")
    private OffsetDateTime updatedAtMin;

    @QueryParam("updatedAtMax")
    private OffsetDateTime updatedAtMax;

    @QueryParam("deletedAtMin")
    private OffsetDateTime deletedAtMin;

    @QueryParam("deletedAtMax")
    private OffsetDateTime deletedAtMax;

    @QueryParam("seeDeleted")
    private Boolean seeDeleted;

    @Min(0)
    @QueryParam("page")
    @Builder.Default
    private int page = 0;

    @Min(1)
    @Max(MAX_SIZE)
    @QueryParam("size")
    @Builder.Default
    private int size = 20;

    public long getOffset() {
        return (long) page * size;
    }

}
