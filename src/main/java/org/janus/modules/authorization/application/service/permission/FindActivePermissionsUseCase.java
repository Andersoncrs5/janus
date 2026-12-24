package org.janus.modules.authorization.application.service.permission;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.port.in.permission.IFindActivePermissionsUseCase;
import org.janus.modules.authorization.port.out.PermissionRepository;

import java.util.Set;

@ApplicationScoped
@RequiredArgsConstructor
public class FindActivePermissionsUseCase implements IFindActivePermissionsUseCase {

    private final PermissionRepository repository;

    @Override
    public Set<String> execute(Set<String> slugs) {
        return slugs.isEmpty() ? Set.of() : repository.findActiveSlugs(slugs);
    }
}
