package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.authentication.domain.event.RefreshTokenReused;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.device.domain.recognition.DeviceSuspicion;
import org.janus.modules.device.port.in.IRecognizeDeviceUseCase;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * Two parties have a token that comes back after it was exchanged, and nothing tells which one is the user: the session
 * ends for both, and nobody trusts its device anymore. Right after the exchange it is more likely that the client sent
 * the token twice.
 */
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class ReusedRefreshTokens {

    private final RefreshTokenRepository refreshTokens;
    private final IManageSessionsUseCase sessions;
    private final SessionRepository repository;
    private final IRecognizeDeviceUseCase devices;
    private final SessionProperties properties;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @ResultTransaction
    public void check(String tokenHash) {
        OffsetDateTime accidentsSince = OffsetDateTime.now(clock).minus(properties.reuseLeeway());
        refreshTokens.findByTokenHash(tokenHash)
                .filter(token -> token.getUsedAt() != null && token.getUsedAt().isBefore(accidentsSince))
                .filter(token -> sessions.end(token.getUserId(), token.getSessionId()).isSuccess())
                .ifPresent(token -> {
                    log.warn("Session {} ended: one of its refresh tokens came back", token.getSessionId());
                    repository.findById(token.getSessionId()).ifPresent(session ->
                            devices.suspect(session.getDeviceId(), DeviceSuspicion.COPIED_SESSION));
                    events.fire(new RefreshTokenReused(token.getUserId(), token.getSessionId()));
                });
    }
}
