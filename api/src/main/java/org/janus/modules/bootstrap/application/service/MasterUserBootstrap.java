package org.janus.modules.bootstrap.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.authorization.domain.access.SystemRoles;
import org.janus.modules.authorization.port.in.userrole.IAssignRoleBySlugUseCase;
import org.janus.modules.authorization.port.out.AccessRepository;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.BootstrapProperties;

/**
 * Lets the first user in, who lets in the others. Once somebody is a master, nothing happens anymore: the first user may
 * get another e-mail, lose the roles or go away.
 */
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class MasterUserBootstrap implements BootstrapStep {

    private final BootstrapProperties properties;
    private final AccessRepository accessRepository;
    private final UserRepository userRepository;
    private final ICreateUserUseCase createUser;
    private final IAssignRoleBySlugUseCase assignRole;

    @Override
    public void execute() {
        if (somebodyIsMaster()) {
            return;
        }
        BootstrapProperties.MasterConfig master = properties.master();
        UserEntity user = userRepository.findByEmail(master.email()).orElseGet(() -> create(master));
        if (!user.getIsEmailVerified()) {
            // Anybody can register with an e-mail that is not theirs
            throw new IllegalStateException("There is no master user, and " + master.email()
                    + " did not confirm the e-mail: set JANUS_BOOTSTRAP_MASTER_EMAIL to somebody else");
        }
        for (String slug : master.roles()) {
            orStop(assignRole.execute(user.getId(), slug));
        }
    }

    private boolean somebodyIsMaster() {
        return accessRepository.findUsersWith(SystemRoles.MASTER).stream()
                .anyMatch(id -> userRepository.findById(id).filter(UserEntity::getIsActive).isPresent());
    }

    private UserEntity create(BootstrapProperties.MasterConfig master) {
        String password = master.password().orElseThrow(() -> new IllegalStateException(
                "There is no master user: set JANUS_BOOTSTRAP_MASTER_PASSWORD to create " + master.email()));
        UserEntity user = orStop(createUser.withVerifiedEmail(
                new CreateUserDTO(master.email(), master.username(), master.fullName(), password)));
        log.info("Master user '{}' created", master.email());
        return user;
    }

    private static <T> T orStop(Result<T> result) {
        if (result.isFailure()) {
            throw new IllegalStateException("Could not prepare the master user: " + result.getError());
        }
        return result.getData();
    }
}
