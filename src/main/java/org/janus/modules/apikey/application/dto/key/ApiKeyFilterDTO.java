package org.janus.modules.apikey.application.dto.key;

import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.filter.FilterBaseDTO;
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
@SortableBy(ApiKeyColumn.class)
public class ApiKeyFilterDTO extends FilterBaseDTO {

    @QueryParam("userId")
    private @Nullable UUID userId;

    @Size(max = 100)
    @QueryParam("name")
    private @Nullable String name;

    @QueryParam("name_match")
    @Builder.Default
    private TextMatch nameMatch = TextMatch.CONTAINS;

    /**
     * How the key starts, to find out whose is a key that appeared in the wrong place.
     */
    @Size(max = 10)
    @QueryParam("start")
    private @Nullable String start;

    @Size(max = 150)
    @QueryParam("permission")
    private @Nullable String permission;

    /**
     * False leaves only the ones that still work.
     */
    @QueryParam("includeExpired")
    private @Nullable Boolean includeExpired;

    @QueryParam("expiresAt_min")
    private @Nullable OffsetDateTime expiresAtMin;

    @QueryParam("expiresAt_max")
    private @Nullable OffsetDateTime expiresAtMax;

    @QueryParam("lastUsedAt_min")
    private @Nullable OffsetDateTime lastUsedAtMin;

    @QueryParam("lastUsedAt_max")
    private @Nullable OffsetDateTime lastUsedAtMax;

    /**
     * Also finds the keys that nobody ever used.
     */
    @QueryParam("notUsedSince")
    private @Nullable OffsetDateTime notUsedSince;
}
