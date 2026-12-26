package org.janus.modules.device.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.modules.device.domain.recognition.DevicePlatform;
import org.janus.shared.domain.base.BaseEntity;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.client.Program;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Something that a user logs in with: a browser or an application, on one device. Two users of the same browser have a
 * device each.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class DeviceEntity extends BaseEntity {

    private UUID userId;

    /**
     * How the user calls it.
     */
    private String name;

    private DevicePlatform platform;

    /**
     * Of the secret that only the device has.
     */
    private String tokenHash;

    /**
     * Of what the client knows about the device, {@code null} when it never said it.
     */
    private String fingerprintHash;

    /**
     * Where it was the last time.
     */
    private String ipAddress;

    private String userAgent;

    private OffsetDateTime lastSeenAt;

    /**
     * Until when a login with this device needs no second factor, {@code null} when the user does not trust it.
     */
    private OffsetDateTime trustedUntil;

    /**
     * When the user threw it out. It stays here for the history.
     */
    private OffsetDateTime revokedAt;

    /**
     * When something happened that looks like somebody else, {@code null} when nothing did or the user said that it is
     * fine.
     */
    private OffsetDateTime suspiciousAt;

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isSuspicious() {
        return suspiciousAt != null;
    }

    public boolean isTrusted(OffsetDateTime now) {
        return !isRevoked() && trustedUntil != null && trustedUntil.isAfter(now);
    }

    /**
     * @return whether the client is a program that can be this one. The token of a browser never leaves it, so another
     *         program with it has a copy
     */
    public boolean couldBe(ClientInfo client) {
        return Program.of(userAgent).couldBe(Program.of(client.userAgent()));
    }

    /**
     * @return whether the client knows the same about the device as the last time. To say nothing now is a difference
     *         too: who copied the token would do that
     */
    public boolean looksLike(ClientInfo client) {
        return fingerprintHash == null || fingerprintHash.equals(client.device().fingerprintHash());
    }

    public void see(ClientInfo client, OffsetDateTime now) {
        ipAddress = client.ipAddress();
        userAgent = client.userAgent();
        fingerprintHash = client.device().fingerprintHash();
        lastSeenAt = now;
    }

    /**
     * The user says that it is theirs, whatever happened before.
     */
    public void trust(OffsetDateTime until) {
        trustedUntil = until;
        suspiciousAt = null;
    }

    public void suspect(OffsetDateTime now) {
        trustedUntil = null;
        suspiciousAt = now;
    }

    public void revoke(OffsetDateTime now) {
        trustedUntil = null;
        revokedAt = now;
    }
}
