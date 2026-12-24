package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.ChangePasswordDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.port.in.auth.IChangePasswordUseCase;
import org.janus.modules.authentication.port.in.session.IIssueTokensUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ChangePasswordUseCase implements IChangePasswordUseCase {

    private final IFindUserByIdUseCase findUserById;
    private final IdentityConfirmation confirmation;
    private final ISetPasswordUseCase setPassword;
    private final IOpenSessionUseCase openSession;
    private final IIssueTokensUseCase issueTokens;

    /**
     * It is not one transaction, because a failure must not undo the record of a wrong password.
     */
    @Override
    public Result<TokenResponse> execute(UUID userId, ChangePasswordDTO dto, ClientInfo client) {
        return findUserById.execute(userId).flatMap(user ->
                confirmation.confirm(user, dto.currentPassword(), dto.code(), client).flatMap(methods ->
                        setPassword.execute(userId, dto.password()).flatMap(changed ->
                                openSession.execute(user, client, methods).map(issueTokens::execute))));
    }
}
