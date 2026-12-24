package org.janus.modules.bootstrap.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.infrastructure.properties.BootstrapProperties;
import org.janus.shared.infrastructure.properties.RegistrationProperties;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class RolesBootstrap implements BootstrapStep {

    private final BootstrapProperties properties;
    private final RegistrationProperties registration;
    private final RoleRepository repository;

    @Override
    public void execute() {
        for (BootstrapProperties.RoleConfig config : properties.roles()) {
            repository.findBySlug(config.slug()).ifPresentOrElse(role -> restoreMark(role, config), () -> create(config));
        }
        registration.defaultRole().filter(slug -> repository.findBySlug(slug).isEmpty()).ifPresent(slug -> {
            throw new IllegalStateException(
                    "The role '" + slug + "' of janus.registration.default-role does not exist");
        });
    }

    private void create(BootstrapProperties.RoleConfig config) {
        repository.insert(RoleEntity.builder()
                .slug(config.slug())
                .name(config.name())
                .description(config.description())
                .isSystem(config.isSystem())
                .build());
        log.info("Role '{}' created", config.slug());
    }

    /**
     * Older versions created the system roles without their mark.
     */
    private void restoreMark(RoleEntity role, BootstrapProperties.RoleConfig config) {
        if (config.isSystem() && !role.getIsSystem()) {
            role.setIsSystem(true);
            repository.save(role);
            log.info("Role '{}' marked as a system role", config.slug());
        }
    }
}
