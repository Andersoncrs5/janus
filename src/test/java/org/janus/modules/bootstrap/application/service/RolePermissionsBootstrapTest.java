package org.janus.modules.bootstrap.application.service;

import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RolePermissionsBootstrap")
class RolePermissionsBootstrapTest {

    private static final Map<String, UUID> PERMISSIONS = Map.of(
            "users:read", UUID.randomUUID(),
            "users:update", UUID.randomUUID(),
            "roles:read", UUID.randomUUID(),
            "audit:read", UUID.randomUUID(),
            "users:custom", UUID.randomUUID());
    private static final RoleEntity MASTER = RoleEntity.builder().id(UUID.randomUUID()).slug("master").build();
    private static final RoleEntity SUPPORT = RoleEntity.builder().id(UUID.randomUUID()).slug("support").build();

    @Mock
    RoleRepository roleRepository;

    @Mock
    PermissionRepository permissionRepository;

    @Mock
    RolePermissionRepository rolePermissionRepository;

    @Captor
    ArgumentCaptor<List<RolePermissionEntity>> grants;

    @BeforeEach
    void setUp() {
        when(permissionRepository.findAll()).thenReturn(PERMISSIONS.entrySet().stream()
                .<PermissionEntity>map(entry -> PermissionEntity.builder().id(entry.getValue()).slug(entry.getKey()).build())
                .toList());
        lenient().when(roleRepository.findBySlug("master")).thenReturn(Optional.of(MASTER));
        lenient().when(roleRepository.findBySlug("support")).thenReturn(Optional.of(SUPPORT));
        lenient().when(rolePermissionRepository.findPermissionIdsWithRevoked(any())).thenReturn(Set.of());
    }

    private void execute(Map<String, String> changes) {
        new RolePermissionsBootstrap(BootstrapConfig.sample(changes), roleRepository, permissionRepository,
                rolePermissionRepository).execute();
    }

    private static UUID[] ids(String... slugs) {
        return Arrays.stream(slugs).map(PERMISSIONS::get).toArray(UUID[]::new);
    }

    @Test
    @DisplayName("grants the configured permissions that match the patterns of each role")
    void grantsPatterns() {
        execute(Map.of());

        verify(rolePermissionRepository, times(2)).insertAll(grants.capture());
        List<RolePermissionEntity> toMaster = grants.getAllValues().getFirst();
        List<RolePermissionEntity> toSupport = grants.getAllValues().getLast();
        assertThat(toMaster).allMatch(grant -> grant.getRoleId().equals(MASTER.getId()))
                .extracting(RolePermissionEntity::getPermissionId)
                .containsExactlyInAnyOrder(ids("users:read", "users:update", "roles:read", "audit:read"));
        assertThat(toSupport).allMatch(grant -> grant.getRoleId().equals(SUPPORT.getId()))
                .allMatch(grant -> grant.getEffect() == PermissionEffectEnum.ALLOW)
                .extracting(RolePermissionEntity::getPermissionId)
                .containsExactlyInAnyOrder(ids("users:read", "users:update", "roles:read"));
    }

    @Test
    @DisplayName("does not grant again what the role has or what an operator revoked")
    void keepsDecisions() {
        when(rolePermissionRepository.findPermissionIdsWithRevoked(MASTER.getId()))
                .thenReturn(Set.copyOf(PERMISSIONS.values()));
        when(rolePermissionRepository.findPermissionIdsWithRevoked(SUPPORT.getId()))
                .thenReturn(Set.of(PERMISSIONS.get("users:read"), PERMISSIONS.get("users:update")));

        execute(Map.of());

        verify(rolePermissionRepository).insertAll(grants.capture());
        assertThat(grants.getValue()).singleElement()
                .returns(SUPPORT.getId(), RolePermissionEntity::getRoleId)
                .returns(PERMISSIONS.get("roles:read"), RolePermissionEntity::getPermissionId);
    }

    @Test
    @DisplayName("refuses to start with a pattern that matches nothing")
    void refusesTypo() {
        assertThatThrownBy(() -> execute(Map.of("janus.bootstrap.roles[1].permissions", "user:*")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("'user:*', in the role 'support', matches no permission");
    }

    @Test
    @DisplayName("leaves a role without permissions alone")
    void withoutPermissions() {
        execute(Map.of("janus.bootstrap.roles[0].permissions", "", "janus.bootstrap.roles[1].permissions", ""));

        verifyNoInteractions(roleRepository, rolePermissionRepository);
    }
}
