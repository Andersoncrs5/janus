package org.janus.modules.identity.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseEntity;

import java.time.OffsetDateTime;
import java.util.Locale;

@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class UserEntity extends BaseEntity {
    public static final String TABLE_NAME = "users";

    private String email;
    private String username;
    private String fullName;

    @Builder.Default
    private Boolean isActive = true;

    @Builder.Default
    private Boolean isEmailVerified = false;

    private OffsetDateTime lastLoginAt;

    /**
     * @return the e-mail as the accounts keep it, so that a space or a capital letter does not make another one
     */
    public static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
