package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.port.in.session.IIssueTokensUseCase;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

@ApplicationScoped
@RequiredArgsConstructor
public class IssueTokensUseCase implements IIssueTokensUseCase {

    private final SessionTokens tokens;

    @Override
    @ResultTransaction
    public TokenResponse execute(OpenedSession opened) {
        return tokens.issue(opened.session(), opened.user()).withDeviceToken(opened.deviceToken());
    }
}
