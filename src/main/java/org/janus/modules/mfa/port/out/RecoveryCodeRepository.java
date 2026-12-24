package org.janus.modules.mfa.port.out;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface RecoveryCodeRepository {

    void insertAll(UUID userId, List<String> hashes);

    /**
     * @return whether the code is of this user and was not used yet; now it is
     */
    boolean use(UUID userId, String hash, OffsetDateTime at);

    long countUnused(UUID userId);

    void deleteByUserId(UUID userId);
}
