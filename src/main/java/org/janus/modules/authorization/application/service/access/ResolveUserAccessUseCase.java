package org.janus.modules.authorization.application.service.access;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.authorization.port.out.AccessRepository;

import java.util.Set;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ResolveUserAccessUseCase implements IResolveUserAccessUseCase {

    private final AccessRepository repository;

    @Override
    public UserAccess execute(UUID userId) {
        Set<String> roles = repository.findRoles(userId);
        return roles.isEmpty() ? UserAccess.NONE : new UserAccess(roles, repository.findGrants(userId));
    }

    @Override
    public UserAccess withoutProvisionedGroups(UUID userId) {
        Set<String> roles = repository.findOwnRoles(userId);
        return roles.isEmpty() ? UserAccess.NONE : new UserAccess(roles, repository.findOwnGrants(userId));
    }
}
