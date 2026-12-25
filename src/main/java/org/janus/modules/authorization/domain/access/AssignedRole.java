package org.janus.modules.authorization.domain.access;

import jakarta.annotation.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A role that a user has, whether the role is turned on or not.
 *
 * @param expiresAt {@code null} when the user has it for good
 */
public record AssignedRole(UUID id, String slug, @Nullable OffsetDateTime expiresAt) {
}
