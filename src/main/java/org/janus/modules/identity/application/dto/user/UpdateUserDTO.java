package org.janus.modules.identity.application.dto.user;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.janus.shared.domain.validations.NullOrNotBlank;
import org.janus.shared.domain.validations.SingleLine;
import org.janus.shared.domain.validations.Username;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateUserDTO {
    @Username
    private String username;

    @NullOrNotBlank
    @Size(max = 150)
    @SingleLine
    private String fullName;
}
