package org.janus.modules.passkey.port.out;

import jakarta.annotation.Nullable;
import org.janus.modules.passkey.domain.ceremony.Ceremony;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface PasskeyChallengeRepository {

    /**
     * @param userId who has to answer, or null when anybody can
     */
    void insert(Ceremony ceremony, @Nullable UUID userId, String challengeHash, OffsetDateTime expiresAt);

    /**
     * @return whether there was one for this ceremony and this user, which did not expire
     */
    boolean delete(Ceremony ceremony, @Nullable UUID userId, String challengeHash, OffsetDateTime now);
}
