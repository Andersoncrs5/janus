package org.janus.modules.bootstrap.application.service;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authorization.domain.access.SystemRoles;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.out.AccessRepository;
import org.janus.modules.bootstrap.port.in.ICreateFirstRecordsUseCase;
import org.janus.shared.infrastructure.properties.BootstrapProperties;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("The first records of the application")
class FirstRecordsTest extends BaseTest {

    @Inject
    ICreateFirstRecordsUseCase firstRecords;

    @Inject
    BootstrapProperties properties;

    @Inject
    AccessRepository accessRepository;

    private RoleEntity role(String slug) {
        return roleRepository.findBySlug(slug).orElseThrow();
    }

    private List<String> grantedTo(String slug) {
        return rolePermissionRepository.findAllByRoleId(role(slug).getId()).stream()
                .flatMap(grant -> permissionRepository.findById(grant.getPermissionId()).stream())
                .map(PermissionEntity::getSlug)
                .toList();
    }

    @Test
    @DisplayName("keep the mark of the system roles")
    void systemRoles() {
        assertThat(List.of(role(SystemRoles.MASTER), role(SystemRoles.ADMIN), role(SystemRoles.USER)))
                .allSatisfy(role -> assertThat(role.getIsSystem()).as(role.getSlug()).isTrue());
    }

    @Test
    @DisplayName("give everything to the master, part of it to the administrator and nothing to the users")
    void permissionsOfEachRole() {
        List<String> everything = properties.permissions().stream()
                .map(BootstrapProperties.PermissionConfig::slug).toList();

        assertThat(grantedTo(SystemRoles.MASTER)).containsAll(everything);
        assertThat(grantedTo(SystemRoles.ADMIN))
                .contains("users:read", "users:update", "roles:create", "user-roles:assign", "audit:read")
                .doesNotContain("users:impersonate", "permissions:create", "system:settings:update");
        assertThat(grantedTo(SystemRoles.USER)).isEmpty();
    }

    @Test
    @DisplayName("give the first user every role in its configuration")
    void rolesOfMasterUser() {
        UUID userId = userRepository.findByEmail(properties.master().email()).orElseThrow().getId();

        assertThat(accessRepository.findRoles(userId)).contains("master", "admin", "user");
    }

    @Test
    @DisplayName("are not repeated when the application starts again")
    void startsAgain() {
        Supplier<List<Long>> counts = () -> List.of(roleRepository.count(), permissionRepository.count(),
                rolePermissionRepository.count(), userRoleRepository.count(), userRepository.count());
        List<Long> before = counts.get();

        firstRecords.execute();

        assertThat(counts.get()).isEqualTo(before);
    }
}
