package org.janus.modules.sso.application.service.session;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.authentication.port.in.session.IResumeSessionUseCase;
import org.janus.modules.sso.application.dto.session.BrowserToken;
import org.janus.modules.sso.domain.session.BrowserSession;
import org.janus.modules.sso.port.in.session.IManageBrowserSessionsUseCase;
import org.janus.modules.sso.port.out.BrowserSessionRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageBrowserSessionsUseCase implements IManageBrowserSessionsUseCase {

    private final BrowserSessionRepository repository;
    private final IResumeSessionUseCase resumeSession;
    private final IManageSessionsUseCase sessions;
    private final SessionProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction
    public BrowserToken open(OpenedSession opened, boolean staysLoggedIn, @Nullable String replaced) {
        if (replaced != null) {
            repository.delete(SecretTokens.hash(replaced));
        }
        return create(opened.session(), staysLoggedIn);
    }

    @Override
    @ResultTransaction
    public BrowserToken renew(String token, OpenedSession opened) {
        boolean staysLoggedIn = repository.delete(SecretTokens.hash(token))
                .map(BrowserSession::staysLoggedIn)
                .orElse(false);
        return create(opened.session(), staysLoggedIn);
    }

    private BrowserToken create(SessionEntity session, boolean staysLoggedIn) {
        String token = SecretTokens.generate();
        repository.insert(SecretTokens.hash(token),
                new BrowserSession(session.getUserId(), session.getId(), staysLoggedIn, OffsetDateTime.now(clock)));
        return new BrowserToken(token, staysLoggedIn ? session.getExpiresAt() : null);
    }

    @Override
    @ResultTransaction
    public Optional<OpenedSession> resume(String token, ClientInfo client) {
        String hash = SecretTokens.hash(token);
        OffsetDateTime now = OffsetDateTime.now(clock);
        Optional<OpenedSession> opened = repository.find(hash)
                .filter(browser -> browser.lastUsedAt().plus(idleTimeoutOf(browser)).isAfter(now))
                .flatMap(browser -> resumeSession.execute(browser.sessionId(), client));
        opened.ifPresent(session -> repository.use(hash, now));
        return opened;
    }

    private Duration idleTimeoutOf(BrowserSession browser) {
        return browser.staysLoggedIn() ? properties.idleTimeout() : properties.browserIdleTimeout();
    }

    @Override
    @ResultTransaction
    public void end(String token) {
        repository.delete(SecretTokens.hash(token))
                .ifPresent(browser -> sessions.end(browser.userId(), browser.sessionId()));
    }
}
