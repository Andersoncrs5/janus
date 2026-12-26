package org.janus.modules.device.application.dto;

import jakarta.annotation.Nullable;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.domain.recognition.DevicePlatform;
import org.janus.shared.domain.client.DeviceMark;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A device, as its user sees it.
 *
 * @param trustedUntil until when a login with it needs no second factor, {@code null} when the user does not trust it
 * @param revokedAt    when it was thrown out, {@code null} when it was not
 * @param suspiciousAt when something happened that looks like somebody else, {@code null} when nothing did
 * @param current      whether the request comes from it, which only its token tells
 */
public record DeviceDTO(
        UUID id,
        String name,
        DevicePlatform platform,
        @Nullable String ipAddress,
        @Nullable String userAgent,
        OffsetDateTime lastSeenAt,
        @Nullable OffsetDateTime trustedUntil,
        @Nullable OffsetDateTime revokedAt,
        @Nullable OffsetDateTime suspiciousAt,
        OffsetDateTime createdAt,
        Boolean current
) {

    public static DeviceDTO of(DeviceEntity device, DeviceMark asking) {
        return new DeviceDTO(
                device.getId(),
                device.getName(),
                device.getPlatform(),
                device.getIpAddress(),
                device.getUserAgent(),
                device.getLastSeenAt(),
                device.getTrustedUntil(),
                device.getRevokedAt(),
                device.getSuspiciousAt(),
                device.getCreatedAt(),
                device.getTokenHash().equals(asking.tokenHash()));
    }
}
