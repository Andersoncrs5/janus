package org.janus.modules.identity.port.out;

import java.util.List;
import java.util.UUID;

/**
 * The hashes of the passwords that the users had.
 */
public interface PasswordHistoryRepository {

    void insert(UUID userId, String passwordHash);

    /**
     * @return the last hashes of the user, the newest first
     */
    List<String> findLast(UUID userId, int limit);

    void deleteAllButLast(UUID userId, int kept);
}
