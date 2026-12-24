package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.RegistrationProperties;

import java.util.Set;

@ApplicationScoped
@RequiredArgsConstructor
public class RegisterUseCase implements IRegisterUseCase {

    private final RegistrationProperties properties;
    private final ICreateUserUseCase createUser;
    private final IOpenSessionUseCase openSession;

    @Override
    @ResultTransaction
    public Result<TokenResponse> execute(CreateUserDTO dto, ClientInfo client) {
        if (!properties.enabled()) {
            return Result.forbidden("Registration is closed");
        }
        return createUser.execute(dto).flatMap(user -> openSession.execute(user, client, Set.of(AuthenticationMethod.PASSWORD))).flatMap(Result::created);
    }
}
