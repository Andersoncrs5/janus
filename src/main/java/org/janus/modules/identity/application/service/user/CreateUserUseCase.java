package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import java.util.Locale;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreateUserUseCase implements ICreateUserUseCase {

    private final UserRepository repository;
    private final UserMapper mapper;

    @Override
    @ResultTransaction
    public Result<UserEntity> execute(CreateUserDTO dto) {
        UserEntity user = mapper.toEntity(dto);
        user.setEmail(dto.getEmail().strip().toLowerCase(Locale.ROOT));
        return guard(() -> Result.success(repository.insert(user)), UserConstraints.ERRORS);
    }
}
