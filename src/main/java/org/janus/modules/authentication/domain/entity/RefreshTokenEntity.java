package org.janus.modules.authentication.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseEntity;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class RefreshTokenEntity extends BaseEntity {
    public static final String TABLE_NAME = "refresh_tokens";

    private UUID sessionId;
    private UUID userId;
    private String tokenHash;

    /**
     * When it was exchanged for another one.
     */
    private OffsetDateTime usedAt;
    private UUID replacedByTokenId;

    @Builder.Default
    private Boolean isRevoked = false;

    private OffsetDateTime expiresAt;
}
