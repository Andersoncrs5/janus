package org.janus.modules.social.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseEntity;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * An account of a user at a provider, with which the user logs in here.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class SocialLoginEntity extends BaseEntity {

    private UUID userId;

    private String provider;

    /**
     * How the provider calls the user.
     */
    private String subject;

    /**
     * What the user knows the account by, such as the e-mail that it has there.
     */
    private String label;

    private OffsetDateTime lastUsedAt;
}
