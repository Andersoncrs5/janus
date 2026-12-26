package org.janus.modules.authorization.application.dto.group;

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

import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(GroupColumn.class)
public class GroupFilterDTO extends FilterBaseDTO {

    @Size(max = 150)
    @QueryParam("name")
    private @Nullable String name;

    @QueryParam("name_match")
    @Builder.Default
    private TextMatch nameMatch = TextMatch.CONTAINS;

    @Size(max = 500)
    @QueryParam("description")
    private @Nullable String description;

    @QueryParam("description_match")
    @Builder.Default
    private TextMatch descriptionMatch = TextMatch.CONTAINS;

    @Size(max = 255)
    @QueryParam("externalId")
    private @Nullable String externalId;

    @QueryParam("isProvisioned")
    private @Nullable Boolean isProvisioned;

    /**
     * Only the groups where this user is.
     */
    @QueryParam("memberId")
    private @Nullable UUID memberId;

    /**
     * Only the groups that give this role.
     */
    @QueryParam("roleId")
    private @Nullable UUID roleId;
}
