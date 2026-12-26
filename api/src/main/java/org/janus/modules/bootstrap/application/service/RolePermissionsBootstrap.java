package org.janus.modules.bootstrap.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.infrastructure.properties.BootstrapProperties;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Gives each role the permissions of its configuration. What an operator revoked later stays revoked.
 */
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class RolePermissionsBootstrap implements BootstrapStep {

    private final BootstrapProperties properties;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;

    @Override
    public void execute() {
        Map<String, UUID> ids = permissionRepository.findAll().stream()
                .collect(Collectors.toMap(PermissionEntity::getSlug, PermissionEntity::getId));
        for (BootstrapProperties.RoleConfig config : properties.roles()) {
            Set<String> slugs = slugsOf(config);
            if (!slugs.isEmpty()) {
                grant(config.slug(), slugs, ids);
            }
        }
    }

    private void grant(String roleSlug, Set<String> slugs, Map<String, UUID> ids) {
        UUID roleId = roleRepository.findBySlug(roleSlug)
                .orElseThrow(() -> new IllegalStateException("The role '" + roleSlug + "' does not exist"))
                .getId();
        Set<UUID> alreadyDecided = rolePermissionRepository.findPermissionIdsWithRevoked(roleId);
        List<RolePermissionEntity> grants = slugs.stream()
                .map(ids::get)
                .filter(id -> !alreadyDecided.contains(id))
                .<RolePermissionEntity>map(id -> RolePermissionEntity.builder().roleId(roleId).permissionId(id).build())
                .toList();
        if (!grants.isEmpty()) {
            rolePermissionRepository.insertAll(grants);
            log.info("Role '{}' received {} permissions", roleSlug, grants.size());
        }
    }

    private Set<String> slugsOf(BootstrapProperties.RoleConfig config) {
        Set<String> slugs = new LinkedHashSet<>();
        for (String pattern : config.permissions().orElse(List.of())) {
            List<String> matching = properties.permissions().stream()
                    .map(BootstrapProperties.PermissionConfig::slug)
                    .filter(slug -> matches(pattern, slug))
                    .toList();
            if (matching.isEmpty()) {
                throw new IllegalStateException(
                        "'" + pattern + "', in the role '" + config.slug() + "', matches no permission");
            }
            slugs.addAll(matching);
        }
        return slugs;
    }

    private static boolean matches(String pattern, String slug) {
        return pattern.endsWith("*")
                ? slug.startsWith(pattern.substring(0, pattern.length() - 1))
                : slug.equals(pattern);
    }
}
