package org.janus.modules.sso.application.service.session;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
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
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.util.Optional;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageBrowserSessionsUseCase implements IManageBrowserSessionsUseCase {

    private final BrowserSessionRepository repository;
    private final IResumeSessionUseCase resumeSession;
    private final IManageSessionsUseCase sessions;
    private final SessionProperties properties;

    @Override
    @Transactional
    public BrowserToken open(OpenedSession opened, boolean staysLoggedIn, @Nullable String replaced) {
        if (replaced != null) {
            repository.delete(SecretTokens.hash(replaced));
        }
        return create(opened.session(), staysLoggedIn);
    }

    @Override
    @Transactional
    public BrowserToken renew(String token, OpenedSession opened) {
        boolean staysLoggedIn = repository.delete(SecretTokens.hash(token))
                .map(BrowserSession::staysLoggedIn)
                .orElse(false);
        return create(opened.session(), staysLoggedIn);
    }

    private BrowserToken create(SessionEntity session, boolean staysLoggedIn) {
        String token = SecretTokens.generate();
        repository.insert(SecretTokens.hash(token),
                new BrowserSession(session.getUserId(), session.getId(), staysLoggedIn));
        return new BrowserToken(token, staysLoggedIn ? session.getExpiresAt() : null);
    }

    @Override
    @Transactional
    public Optional<OpenedSession> resume(String token, ClientInfo client) {
        return repository.find(SecretTokens.hash(token)).flatMap(browser -> resumeSession.execute(
                browser.sessionId(),
                browser.staysLoggedIn() ? properties.idleTimeout() : properties.browserIdleTimeout(),
                client));
    }

    @Override
    @Transactional
    public void end(String token) {
        repository.delete(SecretTokens.hash(token))
                .ifPresent(browser -> sessions.end(browser.userId(), browser.sessionId()));
    }
}
