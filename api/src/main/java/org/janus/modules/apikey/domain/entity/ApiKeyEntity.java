package org.janus.modules.apikey.domain.entity;

import jakarta.annotation.Nullable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseEntity;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * Lets a program act for a user without a login. It may do what is both in its permissions and in the ones that the user
 * has at that moment.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ApiKeyEntity extends BaseEntity {

    private UUID userId;

    /**
     * What the user calls it.
     */
    private String name;

    /**
     * How the key starts, which is enough to recognize it.
     */
    private String start;

    /**
     * SHA-256 of the key. Nobody can show the key again.
     */
    private String hash;

    /**
     * Slugs of the permissions.
     */
    private Set<String> permissions;

    /**
     * Addresses and networks from which the key works. Everywhere when there are none.
     */
    @Builder.Default
    private Set<String> networks = Set.of();

    private OffsetDateTime expiresAt;

    @Nullable
    private OffsetDateTime lastUsedAt;

    /**
     * The address of the last request, {@code null} before the first one.
     */
    @Nullable
    private String lastUsedFrom;
}
