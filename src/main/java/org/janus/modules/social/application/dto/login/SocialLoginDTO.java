package org.janus.modules.social.application.dto.login;

import jakarta.annotation.Nullable;
import org.janus.modules.social.domain.entity.SocialLoginEntity;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * An account at another system with which a user logs in here.
 *
 * @param account    how the user knows it, such as its e-mail
 * @param lastUsedAt {@code null} when nobody logged in with it yet
 */
public record SocialLoginDTO(
        UUID id,
        String provider,
        String account,
        OffsetDateTime addedAt,
        @Nullable OffsetDateTime lastUsedAt
) {
    public static SocialLoginDTO of(SocialLoginEntity login) {
        return new SocialLoginDTO(
                login.getId(), login.getProvider(), login.getLabel(), login.getCreatedAt(), login.getLastUsedAt());
    }

    public static List<SocialLoginDTO> of(List<SocialLoginEntity> logins) {
        return logins.stream().map(SocialLoginDTO::of).toList();
    }
}
