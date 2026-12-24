package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.session.AccessTokenDTO;
import org.janus.modules.authentication.application.dto.session.StepUpDTO;
import org.janus.modules.authentication.application.service.auth.IdentityConfirmation;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.port.in.session.IStepUpUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class StepUpUseCase implements IStepUpUseCase {

    private final IFindUserByIdUseCase findUserById;
    private final IdentityConfirmation confirmation;
    private final SessionRepository sessions;
    private final SessionTokens tokens;
    private final Clock clock;

    @Override
    public Result<AccessTokenDTO> execute(UUID userId, UUID sessionId, StepUpDTO dto, ClientInfo client) {
        return findUserById.execute(userId).flatMap(user ->
                confirmation.confirm(user, dto.password(), dto.code(), client).flatMap(methods ->
                        sessions.authenticate(sessionId, new Authentication(OffsetDateTime.now(clock), methods))
                                .map(session -> Result.ok(AccessTokenDTO.of(tokens.accessToken(session, user))))
                                .orElseGet(() -> Result.<AccessTokenDTO>unauthorized("The session has ended")
                                        .withCode("invalid_token"))));
    }
}
