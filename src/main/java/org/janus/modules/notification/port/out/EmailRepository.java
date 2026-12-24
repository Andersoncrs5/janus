package org.janus.modules.notification.port.out;

import org.janus.modules.notification.domain.email.QueuedEmail;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface EmailRepository {

    void insert(QueuedEmail email);

    /**
     * Takes the e-mail that waits for longer. Nobody else gets it before the given time.
     */
    Optional<QueuedEmail> claim(OffsetDateTime now, OffsetDateTime claimedUntil);

    void postpone(UUID id, OffsetDateTime nextAttemptAt);

    void delete(UUID id);
}
