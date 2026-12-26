package org.janus.modules.oauth.application.dto.client;

import jakarta.validation.constraints.Future;
import org.janus.shared.domain.validations.WithinYears;

import java.time.OffsetDateTime;

/**
 * @param expiresAt when it stops working. Only when somebody takes it away, when there is none here
 */
public record CreateClientSecretDTO(@Future @WithinYears(100) OffsetDateTime expiresAt) {
}
