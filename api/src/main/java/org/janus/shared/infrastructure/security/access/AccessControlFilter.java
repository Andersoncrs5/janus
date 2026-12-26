package org.janus.shared.infrastructure.security.access;

import io.quarkus.security.ForbiddenException;
import jakarta.annotation.Nullable;
import jakarta.annotation.Priority;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.ext.Provider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.shared.domain.security.Caller;

import java.lang.reflect.Method;

/**
 * Decides who gets into each endpoint, before the request is read. An endpoint says who may use it with
 * {@link PermitAll}, {@link RequiresSession} or {@link RequiresPermission}; without any of them nobody gets in.
 */
@Slf4j
@Provider
@Priority(Priorities.AUTHORIZATION)
@RequiredArgsConstructor
public class AccessControlFilter implements ContainerRequestFilter {

    private final CurrentUser currentUser;
    private final ResourceInfo resource;
    private final RequestCaller requestCaller;

    @Override
    public void filter(ContainerRequestContext request) {
        Method endpoint = resource.getResourceMethod();
        if (endpoint.isAnnotationPresent(PermitAll.class)) {
            return;
        }
        Caller caller = currentUser.caller();
        requestCaller.setCaller(caller);
        if (caller.secondFactorMissing() && endpoint.isAnnotationPresent(RequiresPermission.class)) {
            throw StepUpRequiredException.secondFactor();
        }
        if (!isAllowed(caller, endpoint)) {
            log.debug("{} may not use {}", caller.id(), endpoint);
            throw new ForbiddenException(reasonFor(endpoint));
        }
        if (isPersonal(endpoint)) {
            currentUser.requireNoOperator();
        }
        if (needsRecentLogin(endpoint)) {
            currentUser.requireRecentLogin();
        }
    }

    private static boolean isAllowed(Caller caller, Method endpoint) {
        RequiresPermission permission = endpoint.getAnnotation(RequiresPermission.class);
        if (permission != null) {
            return caller.can(permission.value());
        }
        return endpoint.isAnnotationPresent(RequiresSession.class) && caller.type() == Caller.Type.SESSION;
    }

    /**
     * @return nothing for an endpoint that does not say who may use it, because there is nothing that would help
     */
    @Nullable
    private static String reasonFor(Method endpoint) {
        RequiresPermission permission = endpoint.getAnnotation(RequiresPermission.class);
        if (permission != null) {
            return "This needs the permission " + permission.value();
        }
        return endpoint.isAnnotationPresent(RequiresSession.class) ? CurrentUser.PEOPLE_ONLY : null;
    }

    private static boolean isPersonal(Method endpoint) {
        RequiresSession session = endpoint.getAnnotation(RequiresSession.class);
        return session != null && session.personal();
    }

    private static boolean needsRecentLogin(Method endpoint) {
        RequiresSession session = endpoint.getAnnotation(RequiresSession.class);
        RequiresPermission permission = endpoint.getAnnotation(RequiresPermission.class);
        return session != null && session.recent() || permission != null && permission.recent();
    }
}
