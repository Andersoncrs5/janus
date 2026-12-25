package org.janus.modules.social;

import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.domain.visit.Errand;

import java.util.UUID;

/**
 * What the tests of the social login need.
 */
public final class SocialSamples {

    private SocialSamples() {
    }

    public static SocialProfile profile() {
        return new SocialProfile("google", "1077", "ana@example.org", true, "Ana Souza");
    }

    public static SocialLoginEntity login(UUID userId) {
        return SocialLoginEntity.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .provider("google")
                .subject("1077")
                .label("ana@example.org")
                .build();
    }

    public static Errand errand() {
        return new Errand("/account", true, null);
    }
}
