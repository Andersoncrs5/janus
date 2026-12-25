package org.janus.modules.authorization.application.service.access;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.port.in.access.IFindUsersWithPermissionUseCase;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.authorization.port.out.AccessRepository;

import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class FindUsersWithPermissionUseCase implements IFindUsersWithPermissionUseCase {

    private final AccessRepository repository;
    private final IResolveUserAccessUseCase resolveAccess;

    @Override
    public List<UUID> execute(String permission) {
        return repository.findUsersGranted(permission).stream()
                .filter(user -> resolveAccess.execute(user).can(permission))
                .toList();
    }
}
