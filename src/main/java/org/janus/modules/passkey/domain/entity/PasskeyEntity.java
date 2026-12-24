package org.janus.modules.passkey.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseEntity;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * The public part of a key that only the devices of a user have. The user proves who they are by signing something with
 * the other part, after the device recognizes them.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PasskeyEntity extends BaseEntity {

    private UUID userId;

    /**
     * How the authenticator calls it, in base64url.
     */
    private String credentialId;

    /**
     * As COSE writes it (RFC 9052).
     */
    private byte[] publicKey;

    /**
     * How many times it was used, for the authenticators that count.
     */
    private long signCount;

    /**
     * Model of the authenticator.
     */
    private UUID aaguid;

    /**
     * How a browser may reach the authenticator.
     */
    private Set<String> transports;

    /**
     * Whether it can be copied to other devices of the user. It never changes.
     */
    private boolean backupEligible;

    private boolean backedUp;

    private String name;

    private OffsetDateTime lastUsedAt;
}
