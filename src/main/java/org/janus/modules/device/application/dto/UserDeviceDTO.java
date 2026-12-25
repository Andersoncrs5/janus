package org.janus.modules.device.application.dto;

import jakarta.annotation.Nullable;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.domain.recognition.DevicePlatform;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A device, as an operator sees it.
 */
public record UserDeviceDTO(
        UUID id,
        UUID userId,
        String name,
        DevicePlatform platform,
        @Nullable String ipAddress,
        @Nullable String userAgent,
        OffsetDateTime lastSeenAt,
        @Nullable OffsetDateTime trustedUntil,
        @Nullable OffsetDateTime revokedAt,
        @Nullable OffsetDateTime suspiciousAt,
        OffsetDateTime createdAt
) {

    public static UserDeviceDTO of(DeviceEntity device) {
        return new UserDeviceDTO(
                device.getId(),
                device.getUserId(),
                device.getName(),
                device.getPlatform(),
                device.getIpAddress(),
                device.getUserAgent(),
                device.getLastSeenAt(),
                device.getTrustedUntil(),
                device.getRevokedAt(),
                device.getSuspiciousAt(),
                device.getCreatedAt());
    }
}
