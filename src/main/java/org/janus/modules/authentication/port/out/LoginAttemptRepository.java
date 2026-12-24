package org.janus.modules.authentication.port.out;

import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface LoginAttemptRepository
        extends GenericRepository<LoginAttemptEntity, UUID> {

    long countFailedAttemptsByUserId(
            UUID userId,
            OffsetDateTime since
    );

    long countFailedAttemptsByIpAddress(
            String ipAddress,
            OffsetDateTime since
    );

    long countFailedAttemptsByEmail(
            String email,
            OffsetDateTime since
    );

}
