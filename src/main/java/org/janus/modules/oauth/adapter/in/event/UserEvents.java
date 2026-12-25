package org.janus.modules.oauth.adapter.in.event;

import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.interceptor.Interceptor;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.event.SessionEnded;
import org.janus.modules.identity.domain.event.AccountClaimed;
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

    /**
     * After the records of what happened, and before the sessions of the user end, so that an application hears about
     * each login only once.
     */
    private static final int BEFORE_SESSIONS_END = Interceptor.Priority.APPLICATION + 100;

    private final IManageConnectedApplicationsUseCase applications;

    void endAccess(@Observes @Priority(BEFORE_SESSIONS_END) UserDeactivated event) {
        applications.endAll(event.userId());
    }

    void endAccess(@Observes @Priority(BEFORE_SESSIONS_END) UserDeleted event) {
        applications.endAll(event.userId());
    }

    void endAccess(@Observes @Priority(BEFORE_SESSIONS_END) PasswordChanged event) {
        applications.endAll(event.userId());
    }

    void endAccess(@Observes @Priority(BEFORE_SESSIONS_END) AccountClaimed event) {
        applications.endAll(event.userId());
    }

    void logOut(@Observes SessionEnded event) {
        applications.logOut(event.sessionId());
    }
}
