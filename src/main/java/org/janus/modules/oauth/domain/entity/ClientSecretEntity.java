package org.janus.modules.oauth.domain.entity;

import jakarta.annotation.Nullable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseEntity;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A secret of an application. There may be more than one, so the application gets a new one before the old one stops.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ClientSecretEntity extends BaseEntity {

    /**
     * Id of the application.
     */
    private UUID client;

    /**
     * How the secret starts, which is enough to recognize it.
     */
    private String start;

    /**
     * SHA-256 of the secret. Nobody can show the secret again.
     */
    private String hash;

    /**
     * {@code null} when it works until somebody takes it away.
     */
    @Nullable
    private OffsetDateTime expiresAt;

    @Nullable
    private OffsetDateTime lastUsedAt;
}
