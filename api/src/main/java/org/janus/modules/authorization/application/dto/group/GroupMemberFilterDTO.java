package org.janus.modules.authorization.application.dto.group;

import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.filter.PageFilterDTO;
import org.janus.shared.domain.filter.SortableBy;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(GroupMemberColumn.class)
public class GroupMemberFilterDTO extends PageFilterDTO {

    @QueryParam("userId")
    private @Nullable UUID userId;

    @QueryParam("addedById")
    private @Nullable UUID addedById;

    @QueryParam("createdAt_min")
    private @Nullable OffsetDateTime createdAtMin;

    @QueryParam("createdAt_max")
    private @Nullable OffsetDateTime createdAtMax;
}
