package org.janus.modules.authorization.application.dto.group;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseDTO;
import org.jspecify.annotations.Nullable;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class GroupDTO extends BaseDTO {

    private String name;
    private @Nullable String description;
    private Boolean isProvisioned;
    private @Nullable String externalId;
}
