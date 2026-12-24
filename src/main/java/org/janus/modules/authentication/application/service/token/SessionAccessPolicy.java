package org.janus.modules.authentication.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.shared.infrastructure.properties.MfaProperties;

import java.util.Set;

/**
 * Gives the roles that need a second factor only to who logged in with one. Until then the session is worth no more than
 * the one of a user without roles, which is enough to add an authenticator app.
 */
@ApplicationScoped
public class SessionAccessPolicy {

    private final IResolveUserAccessUseCase resolveUserAccess;
    private final Set<String> rolesWithSecondFactor;

    @Inject
    public SessionAccessPolicy(IResolveUserAccessUseCase resolveUserAccess, MfaProperties properties) {
        this.resolveUserAccess = resolveUserAccess;
        this.rolesWithSecondFactor = properties.requiredRoles().orElse(Set.of());
    }

    public SessionAccess accessOf(SessionEntity session) {
        UserAccess access = resolveUserAccess.execute(session.getUserId());
        boolean missing = !session.getAuthentication().isMultiFactor()
                && access.roles().stream().anyMatch(rolesWithSecondFactor::contains);
        return new SessionAccess(missing ? UserAccess.NONE : access, missing);
    }
}
