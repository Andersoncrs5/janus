package org.janus.modules.oauth.adapter.in.event;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.oauth.port.in.connection.IManageConnectedApplicationsUseCase;

/**
 * Ends what applications got from a user when something happens to the user that they have to stop for. Whoever changed
 * the password thinks that somebody else may have known the old one, and may have logged in to applications with it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class UserEvents {

    private final IManageConnectedApplicationsUseCase applications;

    void endAccess(@Observes UserDeactivated event) {
        applications.endAll(event.userId());
    }

    void endAccess(@Observes UserDeleted event) {
        applications.endAll(event.userId());
    }

    void endAccess(@Observes PasswordChanged event) {
        applications.endAll(event.userId());
    }
}
