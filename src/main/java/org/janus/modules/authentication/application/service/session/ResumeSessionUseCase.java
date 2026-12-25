package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.IResumeSessionUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.device.port.in.IRecognizeDeviceUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ResumeSessionUseCase implements IResumeSessionUseCase {

    private final SessionRepository sessions;
    private final IRecognizeDeviceUseCase devices;
    private final IFindUserByIdUseCase findUser;
    private final SessionProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction
    public Optional<OpenedSession> execute(UUID sessionId, ClientInfo client) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        Optional<SessionEntity> session =
                sessions.renew(sessionId, client, now, now.minus(properties.idleTimeout()));
        session.ifPresent(renewed -> devices.see(renewed.getDeviceId(), client));
        return session.flatMap(this::withUser);
    }

    @Override
    public Optional<OpenedSession> find(UUID sessionId) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return sessions.findActiveById(sessionId, now, now.minus(properties.idleTimeout())).flatMap(this::withUser);
    }

    @Override
    @ResultTransaction
    public void keepAlive(UUID sessionId) {
        sessions.use(sessionId, OffsetDateTime.now(clock));
    }

    private Optional<OpenedSession> withUser(SessionEntity session) {
        return Optional.ofNullable(findUser.execute(session.getUserId()).getData())
                .filter(UserEntity::getIsActive)
                .map(user -> new OpenedSession(session, user));
    }
}
