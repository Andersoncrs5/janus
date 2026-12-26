package org.janus.shared.infrastructure.security.access;

import io.quarkus.security.ForbiddenException;
import io.quarkus.security.UnauthorizedException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Tells who makes the current request.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class CurrentUser {

    static final String PEOPLE_ONLY = "Only a person who logged in may do this";
    static final String NO_OPERATORS = "Only the user may do this, and you act as the user";

    private final SecurityIdentity identity;
    private final SessionProperties properties;
    private final Clock clock;

    /**
     * @throws UnauthorizedException when nobody is authenticated
     */
    public Caller caller() {
        Caller caller = CallerIdentity.callerOf(identity);
        if (caller == null) {
            throw new UnauthorizedException();
        }
        return caller;
    }

    /**
     * @throws ForbiddenException when an application acts for itself, which is no user
     */
    public UUID id() {
        UUID userId = caller().userId();
        if (userId == null) {
            throw new ForbiddenException(PEOPLE_ONLY);
        }
        return userId;
    }

    /**
     * @throws StepUpRequiredException when the user logged in too long ago to make a sensitive change
     * @throws ForbiddenException      when it is a program, which cannot log in again, or an operator who acts as the
     *                                 user
     */
    public void requireRecentLogin() {
        requireNoOperator();
        OffsetDateTime loggedInAt = caller().loggedInAt();
        if (loggedInAt == null) {
            throw new ForbiddenException(PEOPLE_ONLY);
        }
        Duration maxAge = properties.recentLogin();
        if (loggedInAt.plus(maxAge).isBefore(OffsetDateTime.now(clock))) {
            throw StepUpRequiredException.recentLogin(maxAge);
        }
    }

    /**
     * @throws ForbiddenException when an operator acts as the user
     */
    public void requireNoOperator() {
        if (caller().operatorId() != null) {
            throw new ForbiddenException(NO_OPERATORS);
        }
    }
}
