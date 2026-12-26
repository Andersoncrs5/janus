package org.janus.modules.authentication.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.shared.domain.base.BaseEntity;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class SessionEntity extends BaseEntity {

    private UUID userId;
    private String ipAddress;
    private String userAgent;

    /**
     * Who really is in the session, {@code null} when it is the user.
     */
    private UUID operatorId;

    /**
     * Why the operator acts as the user, in words of the operator.
     */
    private String operatorReason;

    /**
     * What the user logged in with, {@code null} when nobody knows it anymore.
     */
    private UUID deviceId;

    private Authentication authentication;

    @Builder.Default
    private Boolean isRevoked = false;

    private OffsetDateTime expiresAt;

    /**
     * When the session was opened or renewed for the last time.
     */
    private OffsetDateTime lastUsedAt;
}
