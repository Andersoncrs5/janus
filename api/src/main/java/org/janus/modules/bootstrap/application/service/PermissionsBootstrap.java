package org.janus.modules.bootstrap.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.permission.PermissionPart;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.shared.infrastructure.properties.BootstrapProperties;

import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class PermissionsBootstrap implements BootstrapStep {

    private final BootstrapProperties properties;
    private final PermissionRepository repository;

    @Override
    public void execute() {
        Set<String> existing = repository.findAll().stream()
                .map(PermissionEntity::getSlug)
                .collect(Collectors.toSet());
        for (BootstrapProperties.PermissionConfig config : properties.permissions()) {
            if (!existing.contains(config.slug())) {
                repository.insert(toEntity(config));
                log.info("Permission '{}' created", config.slug());
            }
        }
    }

    private static PermissionEntity toEntity(BootstrapProperties.PermissionConfig config) {
        return PermissionEntity.builder()
                .slug(config.slug())
                .name(config.name())
                .description(config.description())
                .module(PermissionPart.normalize(config.module()))
                .resource(PermissionPart.normalize(config.resource()))
                .action(config.action())
                .riskLevel(config.riskLevel())
                .isActive(config.isActive())
                .isSystem(config.isSystem())
                .metadata(config.metadata().orElse(null))
                .build();
    }
}
