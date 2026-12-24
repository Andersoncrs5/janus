package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.application.dto.credential.CreateUserCredentialsDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.port.in.credential.ICreateUserCredentialsUseCase;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

@ApplicationScoped
@RequiredArgsConstructor
public class RegisterUseCase implements IRegisterUseCase {

    private final ICreateUserUseCase createUser;
    private final ICreateUserCredentialsUseCase createUserCredentials;
    private final IOpenSessionUseCase openSession;

    @Override
    @ResultTransaction
    public Result<TokenResponse> execute(CreateUserDTO dto, ClientInfo client) {
        return createUser.execute(dto).flatMap(user -> createUserCredentials
                .execute(CreateUserCredentialsDTO.init(dto.getPassword(), null), user.getId())
                .flatMap(credentials -> openSession.execute(user, client))
                .flatMap(Result::created));
    }
}
