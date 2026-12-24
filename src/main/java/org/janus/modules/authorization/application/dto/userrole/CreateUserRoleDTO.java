package org.janus.modules.authorization.application.dto.userrole;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CreateUserRoleDTO {
    @NotNull
    private UUID userId;
    @NotNull
    private UUID roleId;
    private @Nullable UUID assignedById;
    @Future
    private @Nullable OffsetDateTime expiresAt;
}
