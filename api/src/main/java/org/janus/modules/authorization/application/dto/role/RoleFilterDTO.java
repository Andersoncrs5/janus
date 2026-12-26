package org.janus.modules.authorization.application.dto.role;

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

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(RoleColumn.class)
public class RoleFilterDTO extends FilterBaseDTO {

    @Size(max = 100)
    @QueryParam("name")
    private @Nullable String name;

    @QueryParam("name_match")
    @Builder.Default
    private TextMatch nameMatch = TextMatch.CONTAINS;

    @Size(max = 150)
    @QueryParam("slug")
    private @Nullable String slug;

    @QueryParam("slug_match")
    @Builder.Default
    private TextMatch slugMatch = TextMatch.CONTAINS;

    @Size(max = 255)
    @QueryParam("description")
    private @Nullable String description;

    @QueryParam("description_match")
    @Builder.Default
    private TextMatch descriptionMatch = TextMatch.CONTAINS;

    @QueryParam("isSystem")
    private @Nullable Boolean isSystem;

    @QueryParam("isActive")
    private @Nullable Boolean isActive;
}
