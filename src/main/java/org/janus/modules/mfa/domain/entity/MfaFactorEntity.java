package org.janus.modules.mfa.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.modules.mfa.domain.factor.MfaFactorType;
import org.janus.shared.domain.base.BaseEntity;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * What a user has, besides knowing the password.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class MfaFactorEntity extends BaseEntity {

    private UUID userId;

    private MfaFactorType type;

    /**
     * Encrypted.
     */
    private String secret;

    private String friendlyName;

    /**
     * When the user proved that it works. Until then it does not count.
     */
    private OffsetDateTime enabledAt;

    /**
     * Step of the last code that was accepted, because each one works once.
     */
    private Long lastUsedStep;

    public boolean isEnabled() {
        return enabledAt != null;
    }
}
