package org.janus.modules.authorization.application.dto.role;

import jakarta.ws.rs.QueryParam;
import lombok.Getter;
import lombok.Setter;
import org.janus.shared.domain.base.FilterBaseDTO;

import java.util.List;

@Getter
@Setter
public class RoleFilterDTO extends FilterBaseDTO {

    @QueryParam("name")
    private String name;

    @QueryParam("description")
    private String description;

    @QueryParam("slug")
    private String slug;

    @QueryParam("isSystem")
    private Boolean isSystem;

    @QueryParam("isActive")
    private Boolean isActive;

    @QueryParam("orders")
    private List<RoleOrder> orders = List.of(RoleOrder.CREATED_AT);
}
