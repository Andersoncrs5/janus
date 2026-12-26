package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.application.service.watch.UnusualLogins;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.event.SessionEnded;
import org.janus.modules.authentication.domain.event.SessionStarted;
import org.janus.modules.authentication.domain.event.UnusualLogin;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.domain.session.LoginOddity;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.device.application.dto.RecognizedDevice;
import org.janus.modules.device.port.in.IRecognizeDeviceUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IRecordLoginUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.LoginProperties;
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Set;

@ApplicationScoped
@RequiredArgsConstructor
public class OpenSessionUseCase implements IOpenSessionUseCase {

    private final SessionRepository sessions;
    private final IRecognizeDeviceUseCase devices;
    private final UnusualLogins unusualLogins;
    private final IRecordLoginUseCase recordLogin;
    private final SessionProperties properties;
    private final LoginProperties loginProperties;
    private final Clock clock;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<OpenedSession> execute(UserEntity user, ClientInfo client, Set<AuthenticationMethod> methods) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (!recordLogin.execute(user.getId(), now)) {
            return Result.<OpenedSession>forbidden("This account is not active").withCode("account_not_active");
        }
        if (loginProperties.requireVerifiedEmail() && !user.getIsEmailVerified()) {
            return Result.<OpenedSession>forbidden("Confirm your e-mail to log in").withCode("email_not_verified");
        }
        RecognizedDevice device = devices.execute(user.getId(), client);
        Set<LoginOddity> oddities = unusualLogins.look(user.getId(), client, device);
        SessionEntity session = sessions.insert(SessionEntity.builder()
                .userId(user.getId())
                .ipAddress(client.ipAddress())
                .userAgent(client.userAgent())
                .deviceId(device.id())
                .authentication(new Authentication(now, methods))
                .lastUsedAt(now)
                .expiresAt(now.plus(properties.lifetime()))
                .build());
        events.fire(new SessionStarted(user.getId(), session.getId()));
        if (!oddities.isEmpty()) {
            events.fire(new UnusualLogin(user.getId(), session.getId(), oddities, client));
        }
        sessions.revokeLeastUsed(user.getId(), properties.maxPerUser(), now)
                .forEach(ended -> events.fire(new SessionEnded(user.getId(), ended)));
        return Result.ok(new OpenedSession(session, user, device.newToken()));
    }
}
