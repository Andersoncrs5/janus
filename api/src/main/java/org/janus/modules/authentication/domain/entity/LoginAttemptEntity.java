package org.janus.modules.authentication.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseEntity;

import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class LoginAttemptEntity extends BaseEntity {

    public static final String TABLE_NAME = "login_attempts";

    private UUID userId;
    private String emailAttempted;
    private String ipAddress;
    private String userAgent;
    private Boolean success;
    private String failureReason;
}
