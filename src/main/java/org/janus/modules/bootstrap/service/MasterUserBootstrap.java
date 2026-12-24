package org.janus.modules.bootstrap.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.modules.authorization.port.out.UserRoleRepository;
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
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;

    @Override
    public void execute() {
        BootstrapProperties.MasterConfig master = properties.master();
        UUID userId = userRepository.findByEmail(master.email()).orElseGet(() -> create(master)).getId();
        for (String slug : master.roles()) {
            assign(userId, slug);
        }
    }

    private UserEntity create(BootstrapProperties.MasterConfig master) {
        Result<UserEntity> created = createUser
                .execute(new CreateUserDTO(master.email(), master.username(), master.fullName(), master.password()))
                .flatMap(user -> createUserCredentials
                        .execute(CreateUserCredentialsDTO.init(master.password(), null), user.getId())
                        .map(credentials -> user));
        if (created.isFailure()) {
            throw new IllegalStateException("Could not create the master user: " + created.getErrors());
        }
        log.info("Master user '{}' created", master.email());
        return created.getData();
    }

    private void assign(UUID userId, String slug) {
        UUID roleId = roleRepository.findBySlug(slug)
                .orElseThrow(() -> new IllegalStateException("The role '" + slug + "' does not exist"))
                .getId();
        if (!userRoleRepository.existsByUserIdAndRoleId(userId, roleId)) {
            userRoleRepository.insert(UserRoleEntity.builder().userId(userId).roleId(roleId).build());
            log.info("Role '{}' assigned to the master user", slug);
        }
    }
}
