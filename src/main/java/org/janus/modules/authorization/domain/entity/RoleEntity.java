package org.janus.modules.authorization.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseEntity;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class RoleEntity extends BaseEntity {

    private String name;
    private String description;
    private String slug;

    @Builder.Default
    private Boolean isActive = true;

    @Builder.Default
    private Boolean isSystem = false;
}
