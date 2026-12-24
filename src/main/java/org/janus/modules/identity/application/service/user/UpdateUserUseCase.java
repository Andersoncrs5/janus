package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IUpdateUserUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class UpdateUserUseCase implements IUpdateUserUseCase {

    private final UserRepository repository;
    private final UserMapper mapper;

    @Override
    @ResultTransaction
    public Result<UserEntity> execute(UUID id, UpdateUserDTO dto) {
        UserEntity user = repository.findByIdForUpdate(id).orElse(null);
        if (user == null) {
            return Result.notFound("User not found");
        }
        mapper.updateEntityFromDto(dto, user);
        return guard(() -> Result.success(repository.save(user)), UserConstraints.ERRORS);
    }
}
