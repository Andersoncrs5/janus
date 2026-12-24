package org.janus.modules.bootstrap.service;

import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.shared.domain.enums.permission.PermissionModule;
import org.janus.shared.domain.enums.permission.PermissionResource;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PermissionsBootstrap")
class PermissionsBootstrapTest {

    @Mock
    PermissionRepository repository;

    @Captor
    ArgumentCaptor<PermissionEntity> permission;

    @Test
    @DisplayName("creates only the permissions whose slug does not exist")
    void createsMissing() {
        when(repository.findAll()).thenReturn(List.of(
                PermissionEntity.builder().slug("users:read").name("Renamed by an operator").build(),
                PermissionEntity.builder().slug("roles:read").build(),
                PermissionEntity.builder().slug("custom:thing").build()));

        new PermissionsBootstrap(BootstrapConfig.sample(Map.of(
                "janus.bootstrap.permissions[3].metadata", "{\"a\":1}")), repository).execute();

        InOrder order = inOrder(repository);
        order.verify(repository).findAll();
        order.verify(repository, times(2)).insert(permission.capture());
        order.verifyNoMoreInteractions();
        assertThat(permission.getAllValues()).extracting(PermissionEntity::getSlug)
                .containsExactly("users:update", "audit:read");
        assertThat(permission.getValue())
                .returns("Name of audit:read", PermissionEntity::getName)
                .returns("Description of audit:read", PermissionEntity::getDescription)
                .returns(PermissionModule.AUTHORIZATION, PermissionEntity::getModule)
                .returns(PermissionResource.AUDIT_LOG, PermissionEntity::getResource)
                .returns("read", PermissionEntity::getAction)
                .returns(PermissionRiskLevel.HIGH, PermissionEntity::getRiskLevel)
                .returns(true, PermissionEntity::getIsActive)
                .returns(true, PermissionEntity::getIsSystem)
                .returns("{\"a\":1}", PermissionEntity::getMetadata)
                .returns(null, PermissionEntity::getCreatedBy);
    }
}
