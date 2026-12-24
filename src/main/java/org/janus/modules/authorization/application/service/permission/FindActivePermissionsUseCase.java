package org.janus.modules.authorization.application.service.permission;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.port.in.permission.IFindActivePermissionsUseCase;
import org.janus.modules.authorization.port.out.PermissionRepository;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@ApplicationScoped
@RequiredArgsConstructor
public class FindActivePermissionsUseCase implements IFindActivePermissionsUseCase {

    private final PermissionRepository repository;

    @Override
    public Set<String> execute(Set<String> slugs) {
        return find(slugs).stream().map(PermissionEntity::getSlug).collect(Collectors.toSet());
    }

    @Override
    public List<PermissionEntity> find(Set<String> slugs) {
        return slugs.isEmpty() ? List.of() : repository.findActive(slugs);
    }
}
