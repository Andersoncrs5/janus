package org.janus.modules.authorization.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseEntity;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;

import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PermissionEntity extends BaseEntity {

    private String name;
    private String slug;
    private String description;

    /**
     * Part of the application that the permission is about, such as {@code BILLING}.
     */
    private String module;
    /**
     * What the permission lets somebody deal with, such as {@code INVOICE}.
     */
    private String resource;
    private String action;
    private PermissionRiskLevel riskLevel;

    private Boolean isActive;
    private Boolean isSystem;

    private String metadata;
    private UUID createdBy;

}
