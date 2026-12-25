package org.janus.modules.identity.application.dto.user;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.janus.shared.domain.validations.NullOrNotBlank;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateUserDTO {
    @Pattern(regexp = "\\S+", message = "must not be empty or have spaces")
    @Size(max = 100)
    private String username;

    @NullOrNotBlank
    @Size(max = 150)
    private String fullName;
}
