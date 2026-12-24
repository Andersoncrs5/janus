package org.janus.modules.authorization.application.service.permission;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.permission.PermissionFilterDTO;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.port.in.permission.IFindAllPermissionsUseCase;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.shared.domain.page.Page;

@ApplicationScoped
@RequiredArgsConstructor
public class FindAllPermissionsUseCase implements IFindAllPermissionsUseCase {

    private final PermissionRepository repository;

    @Override
    public Page<PermissionEntity> execute(PermissionFilterDTO dto) {
        return repository.findAll(dto);
    }
}
