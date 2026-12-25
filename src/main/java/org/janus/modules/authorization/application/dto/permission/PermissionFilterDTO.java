package org.janus.modules.authorization.application.dto.permission;

import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;
import org.janus.shared.domain.filter.FilterBaseDTO;
import org.janus.shared.domain.filter.SortableBy;
import org.janus.shared.domain.filter.TextMatch;
import org.jspecify.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(PermissionColumn.class)
public class PermissionFilterDTO extends FilterBaseDTO {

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

    @Size(max = 50)
    @QueryParam("action")
    private @Nullable String action;

    @QueryParam("action_match")
    @Builder.Default
    private TextMatch actionMatch = TextMatch.CONTAINS;

    @Size(max = 50)
    @QueryParam("module")
    private @Nullable Set<@Size(max = 50) String> module;

    @Size(max = 50)
    @QueryParam("resource")
    private @Nullable Set<@Size(max = 50) String> resource;

    @Size(max = 4)
    @QueryParam("riskLevel")
    private @Nullable Set<PermissionRiskLevel> riskLevel;

    @QueryParam("isActive")
    private @Nullable Boolean isActive;

    @QueryParam("isSystem")
    private @Nullable Boolean isSystem;

    @QueryParam("createdBy")
    private @Nullable UUID createdBy;
}
