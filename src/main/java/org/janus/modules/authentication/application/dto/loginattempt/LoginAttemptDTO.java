package org.janus.modules.authentication.application.dto.loginattempt;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseDTO;

import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class LoginAttemptDTO extends BaseDTO {
    private UUID userId;
    private String emailAttempted;
    private String ipAddress;
    private String userAgent;
    private Boolean success;
    private String failureReason;
}
