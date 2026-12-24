package org.janus.modules.authorization.application.service.role;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.role.RoleFilterDTO;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.in.role.IFindAllRolesUseCase;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

@ApplicationScoped
@RequiredArgsConstructor
public class FindAllRolesUseCase implements IFindAllRolesUseCase {

    private final RoleRepository repository;

    @Override
    public Page<RoleEntity> execute(RoleFilterDTO dto) {
        return repository.findAll(dto);
    }

}
