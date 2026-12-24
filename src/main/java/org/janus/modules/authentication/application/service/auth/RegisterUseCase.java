package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.authorization.port.in.userrole.IAssignRoleBySlugUseCase;
import org.janus.modules.identity.application.dto.credential.CreateUserCredentialsDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.port.in.credential.ICreateUserCredentialsUseCase;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.RegistrationProperties;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class RegisterUseCase implements IRegisterUseCase {

    private final RegistrationProperties properties;
    private final ICreateUserUseCase createUser;
    private final ICreateUserCredentialsUseCase createUserCredentials;
    private final IAssignRoleBySlugUseCase assignRole;
    private final IOpenSessionUseCase openSession;

    @Override
    @ResultTransaction
    public Result<TokenResponse> execute(CreateUserDTO dto, ClientInfo client) {
        if (!properties.enabled()) {
            return Result.forbidden("Registration is closed");
        }
        return createUser.execute(dto).flatMap(user -> createUserCredentials
                .execute(CreateUserCredentialsDTO.init(dto.getPassword(), null), user.getId())
                .flatMap(credentials -> assignDefaultRole(user.getId()))
                .flatMap(assigned -> openSession.execute(user, client))
                .flatMap(Result::created));
    }

    private Result<Void> assignDefaultRole(UUID userId) {
        return properties.defaultRole().map(slug -> assignRole.execute(userId, slug)).orElseGet(Result::ok);
    }
}
