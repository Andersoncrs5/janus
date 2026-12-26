package org.janus.modules.authorization.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseEntity;
import org.jspecify.annotations.Nullable;

/**
 * People who get the same roles.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class GroupEntity extends BaseEntity {

    private String name;
    private @Nullable String description;

    /**
     * Whether another system decides who is in it, instead of the operators.
     */
    @Builder.Default
    private Boolean isProvisioned = false;

    /**
     * How the other system calls it.
     */
    private @Nullable String externalId;
}
