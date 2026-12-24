package org.janus.modules.authorization.application.service.role;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.role.CreateRoleDTO;
import org.janus.modules.authorization.application.mapper.RoleMapper;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.in.role.ICreateRoleUseCase;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreateRoleUseCase implements ICreateRoleUseCase {

    private final RoleRepository repository;
    private final RoleMapper mapper;

    @Override
    @ResultTransaction
    public Result<RoleEntity> execute(CreateRoleDTO dto) {
        return guard(() -> Result.created(repository.insert(mapper.toEntity(dto))), RoleConstraints.ERRORS);
    }
}
