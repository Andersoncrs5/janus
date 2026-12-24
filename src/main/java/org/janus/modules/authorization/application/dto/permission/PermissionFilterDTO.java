package org.janus.modules.authorization.application.dto.permission;

import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.FilterBaseDTO;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PermissionFilterDTO extends FilterBaseDTO {


    @QueryParam("name")
    private String name;


    @QueryParam("slug")
    private String slug;


    @QueryParam("module")
    private Set<String> module;


    @QueryParam("resource")
    private Set<String> resource;


    @QueryParam("action")
    private String action;


    @QueryParam("riskLevel")
    private Set<PermissionRiskLevel> riskLevel;


    @QueryParam("isActive")
    private Boolean isActive;


    @QueryParam("isSystem")
    private Boolean isSystem;


    @QueryParam("createdBy")
    private UUID createdBy;


    @QueryParam("orders")
    @Builder.Default
    private List<PermissionOrder> orders = List.of(PermissionOrder.CREATED_AT);
}
