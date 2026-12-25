package org.janus.modules.bootstrap;

import io.quarkus.runtime.StartupEvent;
import org.janus.modules.bootstrap.service.JobsBootstrap;
import org.janus.modules.bootstrap.service.MasterUserBootstrap;
import org.janus.modules.bootstrap.service.PermissionsBootstrap;
import org.janus.modules.bootstrap.service.RolePermissionsBootstrap;
import org.janus.modules.bootstrap.service.RolesBootstrap;
import org.janus.modules.bootstrap.service.SigningKeysBootstrap;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ApplicationBootstrap")
class ApplicationBootstrapTest {

    @Mock
    AdvisoryLock lock;

    @Mock
    SigningKeysBootstrap signingKeys;

    @Mock
    RolesBootstrap roles;

    @Mock
    PermissionsBootstrap permissions;

    @Mock
    RolePermissionsBootstrap rolePermissions;

    @Mock
    MasterUserBootstrap masterUser;

    @Mock
    JobsBootstrap jobs;

    @InjectMocks
    ApplicationBootstrap bootstrap;

    @Test
    @DisplayName("waits for its turn and then creates each kind of record after the ones it depends on")
    void runsInOrder() {
        bootstrap.onStart(new StartupEvent());

        InOrder order = inOrder(lock, signingKeys, roles, permissions, rolePermissions, masterUser, jobs);
        order.verify(lock).acquire("janus.bootstrap");
        order.verify(signingKeys).execute();
        order.verify(roles).execute();
        order.verify(permissions).execute();
        order.verify(rolePermissions).execute();
        order.verify(masterUser).execute();
        order.verify(jobs).execute();
        order.verifyNoMoreInteractions();
    }

    @Test
    @DisplayName("stops at the first step that fails")
    void stopsAtFailure() {
        doThrow(new IllegalStateException("no")).when(permissions).execute();

        assertThatThrownBy(() -> bootstrap.onStart(new StartupEvent())).hasMessage("no");
        verifyNoInteractions(rolePermissions, masterUser);
    }
}
