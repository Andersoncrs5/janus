package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.event.SessionEnded;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.authentication.port.out.LoginChallengeRepository;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageSessionsUseCase implements IManageSessionsUseCase {

    private final SessionRepository repository;
    private final LoginChallengeRepository logins;
    private final SessionProperties properties;
    private final Clock clock;
    private final Event<DomainEvent> events;

    @Override
    public List<SessionEntity> findActive(UUID userId) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return repository.findActiveByUserId(userId, now, now.minus(properties.idleTimeout()));
    }

    @Override
    @ResultTransaction
    public Result<Void> end(UUID userId, UUID sessionId) {
        return announce(userId, repository.revoke(sessionId, userId)) == 0
                ? Result.notFound("Session not found")
                : Result.ok();
    }

    @Override
    @ResultTransaction
    public int endOthers(UUID userId, UUID keptSessionId) {
        return announce(userId, repository.revokeOthers(userId, keptSessionId));
    }

    @Override
    @ResultTransaction
    public void endOnDevice(UUID userId, UUID deviceId) {
        announce(userId, repository.revokeAllByDeviceId(deviceId));
    }

    @Override
    @ResultTransaction
    public int endAll(UUID userId) {
        logins.deleteByUserId(userId);
        repository.revokeAllByOperatorId(userId).forEach(session ->
                events.fire(new SessionEnded(session.getUserId(), session.getId())));
        return announce(userId, repository.revokeAllByUserId(userId));
    }

    /**
     * @return how many ended
     */
    private int announce(UUID userId, List<UUID> ended) {
        ended.forEach(session -> events.fire(new SessionEnded(userId, session)));
        return ended.size();
    }
}
