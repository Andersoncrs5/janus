package org.janus.modules.bootstrap;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.bootstrap.service.JobsBootstrap;
import org.janus.modules.bootstrap.service.MasterUserBootstrap;
import org.janus.modules.bootstrap.service.PermissionsBootstrap;
import org.janus.modules.bootstrap.service.RolePermissionsBootstrap;
import org.janus.modules.bootstrap.service.RolesBootstrap;
import org.janus.modules.bootstrap.service.SigningKeysBootstrap;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

/**
 * Creates the records that the application needs to work. Instances that start together take turns, and either all
 * the records are created or none is.
 */
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class ApplicationBootstrap {

    private final AdvisoryLock lock;
    private final SigningKeysBootstrap signingKeys;
    private final RolesBootstrap roles;
    private final PermissionsBootstrap permissions;
    private final RolePermissionsBootstrap rolePermissions;
    private final MasterUserBootstrap masterUser;
    private final JobsBootstrap jobs;

    @ResultTransaction
    public void onStart(@Observes StartupEvent event) {
        lock.acquire("janus.bootstrap");
        signingKeys.execute();
        roles.execute();
        permissions.execute();
        rolePermissions.execute();
        masterUser.execute();
        jobs.execute();
        log.info("The initial records are in place");
    }
}
