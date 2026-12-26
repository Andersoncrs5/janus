package org.janus.modules.oauth.adapter.in.security;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.port.in.token.IAuthenticateApplicationUseCase;
import org.janus.shared.domain.security.ApplicationTokens;
import org.janus.shared.domain.security.Caller;

import java.util.Optional;

@ApplicationScoped
@RequiredArgsConstructor
public class ApplicationTokenHolders implements ApplicationTokens {

    private final IAuthenticateApplicationUseCase authenticateApplication;

    @Override
    public Optional<Caller> holderOf(String token) {
        return authenticateApplication.execute(token);
    }

    @Override
    public Optional<Caller> formerHolderOf(String token) {
        return authenticateApplication.recognize(token);
    }
}
