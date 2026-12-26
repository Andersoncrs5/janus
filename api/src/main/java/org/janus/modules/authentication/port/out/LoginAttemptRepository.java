package org.janus.modules.authentication.port.out;

import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface LoginAttemptRepository extends GenericRepository<LoginAttemptEntity, UUID> {

    /**
     * @param since leaves out what came before
     * @return how many times somebody could not log in as the user, after the last time that somebody could
     */
    long countFailuresInARow(UUID userId, OffsetDateTime since);
}
