package org.janus.modules.apikey;

import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.key.ApiKeySecret;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

/**
 * Keys for the tests.
 */
public final class ApiKeySamples {

    private ApiKeySamples() {
    }

    public static ApiKeyEntity keyOf(UUID userId, ApiKeySecret secret, String... permissions) {
        return ApiKeyEntity.builder()
                .userId(userId)
                .name("Payroll")
                .start(secret.start())
                .hash(secret.hash())
                .permissions(Set.of(permissions))
                .expiresAt(OffsetDateTime.now().plusDays(1).truncatedTo(ChronoUnit.MICROS))
                .build();
    }
}
