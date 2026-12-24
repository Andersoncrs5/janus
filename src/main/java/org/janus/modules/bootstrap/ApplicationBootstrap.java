package org.janus.modules.bootstrap;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.bootstrap.service.MasterRoleBootstrap;
import org.janus.modules.bootstrap.service.MasterUserBootstrap;
import org.janus.modules.bootstrap.service.PermissionsBootstrap;
import org.janus.modules.bootstrap.service.RolePermissionsBootstrap;
import org.janus.modules.bootstrap.service.RolesBootstrap;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class ApplicationBootstrap {

    private final RolesBootstrap roles;
    private final PermissionsBootstrap permissions;
    private final RolePermissionsBootstrap rolePermissions;
    private final MasterUserBootstrap masterUser;
    private final MasterRoleBootstrap masterRole;

    public void onStart(@Observes StartupEvent event) {
        log.info("Starting application data bootstrap...");

        roles.execute();
        permissions.execute();
        rolePermissions.execute();
        masterUser.execute();
        masterRole.execute();

        log.info("Application data bootstrap completed successfully.");
    }
}
