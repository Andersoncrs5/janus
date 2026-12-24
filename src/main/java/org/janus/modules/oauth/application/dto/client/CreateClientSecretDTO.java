package org.janus.modules.oauth.application.dto.client;

import jakarta.validation.constraints.Future;

import java.time.OffsetDateTime;

/**
 * @param expiresAt when it stops working. Only when somebody takes it away, when there is none here
 */
public record CreateClientSecretDTO(@Future OffsetDateTime expiresAt) {
}
