package org.janus.shared.domain.filter;

import jakarta.validation.constraints.PositiveOrZero;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The filters of everything that has a version and stays in the database after somebody deletes it.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class FilterBaseDTO extends PageFilterDTO {

    @QueryParam("id")
    private @Nullable UUID id;

    @PositiveOrZero
    @QueryParam("version_min")
    private @Nullable Long versionMin;

    @PositiveOrZero
    @QueryParam("version_max")
    private @Nullable Long versionMax;

    @QueryParam("createdAt_min")
    private @Nullable OffsetDateTime createdAtMin;

    @QueryParam("createdAt_max")
    private @Nullable OffsetDateTime createdAtMax;

    @QueryParam("updatedAt_min")
    private @Nullable OffsetDateTime updatedAtMin;

    @QueryParam("updatedAt_max")
    private @Nullable OffsetDateTime updatedAtMax;

    @QueryParam("deletedAt_min")
    private @Nullable OffsetDateTime deletedAtMin;

    @QueryParam("deletedAt_max")
    private @Nullable OffsetDateTime deletedAtMax;

    /**
     * Whether the deleted ones are in the list too.
     */
    @QueryParam("seeDeleted")
    private @Nullable Boolean seeDeleted;
}
