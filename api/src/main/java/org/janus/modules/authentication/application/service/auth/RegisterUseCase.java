package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.LoginProperties;
import org.janus.shared.infrastructure.properties.RegistrationProperties;

import java.util.Set;

@ApplicationScoped
@RequiredArgsConstructor
public class RegisterUseCase implements IRegisterUseCase {

    private final RegistrationProperties properties;
    private final LoginProperties loginProperties;
    private final ICreateUserUseCase createUser;
    private final IOpenSessionUseCase openSession;

    @Override
    public boolean isOpen() {
        return properties.enabled();
    }

    @Override
    @ResultTransaction
    public Result<LoginOutcome> execute(CreateUserDTO dto, ClientInfo client) {
        if (!isOpen()) {
            return Result.<LoginOutcome>forbidden("Registration is closed").withCode("registration_closed");
        }
        return createUser.execute(dto).flatMap(user -> start(user, dto, client)).flatMap(Result::created);
    }

    private Result<LoginOutcome> start(UserEntity user, CreateUserDTO dto, ClientInfo client) {
        if (dto.getPassword() == null || loginProperties.requireVerifiedEmail()) {
            return Result.ok(new LoginOutcome.EmailNotVerified());
        }
        return openSession.execute(user, client, Set.of(AuthenticationMethod.PASSWORD))
                .map(LoginOutcome.Authenticated::new);
    }
}
