package org.janus.modules.bootstrap.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.authorization.port.in.userrole.IAssignRoleBySlugUseCase;
import org.janus.modules.identity.application.dto.credential.CreateUserCredentialsDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.ICreateUserCredentialsUseCase;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.BootstrapProperties;

import java.util.UUID;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class MasterUserBootstrap implements BootstrapStep {

    private final BootstrapProperties properties;
    private final UserRepository userRepository;
    private final ICreateUserUseCase createUser;
    private final ICreateUserCredentialsUseCase createUserCredentials;
    private final IAssignRoleBySlugUseCase assignRole;

    @Override
    public void execute() {
        BootstrapProperties.MasterConfig master = properties.master();
        UUID userId = userRepository.findByEmail(master.email()).orElseGet(() -> create(master)).getId();
        for (String slug : master.roles()) {
            orStop(assignRole.execute(userId, slug));
        }
    }

    private UserEntity create(BootstrapProperties.MasterConfig master) {
        String password = master.password().orElseThrow(() -> new IllegalStateException(
                "There is no master user: set JANUS_BOOTSTRAP_MASTER_PASSWORD to create " + master.email()));
        UserEntity user = orStop(createUser.execute(
                new CreateUserDTO(master.email(), master.username(), master.fullName(), password)));
        orStop(createUserCredentials.execute(CreateUserCredentialsDTO.init(password, null), user.getId()));
        log.info("Master user '{}' created", master.email());
        return user;
    }

    private static <T> T orStop(Result<T> result) {
        if (result.isFailure()) {
            throw new IllegalStateException("Could not prepare the master user: " + result.getFirstError());
        }
        return result.getData();
    }
}
