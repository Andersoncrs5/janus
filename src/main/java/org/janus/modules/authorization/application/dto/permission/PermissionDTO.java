package org.janus.modules.authorization.application.dto.permission;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseDTO;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;

import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PermissionDTO extends BaseDTO {

    private String name;
    private String slug;
    private String description;

    private String module;
    private String resource;
    private String action;
    private PermissionRiskLevel riskLevel;

    private Boolean isActive;
    private Boolean isSystem;

    private String metadata;
    private UUID createdBy;
}
