package org.janus.modules.identity.application.service.user;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.application.service.link.EmailLinks;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.UserCreated;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.Locale;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreateUserUseCase implements ICreateUserUseCase {

    private final UserRepository repository;
    private final UserMapper mapper;
    private final ISetPasswordUseCase setPassword;
    private final EmailLinks links;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<UserEntity> execute(CreateUserDTO dto) {
        return create(dto, false);
    }

    @Override
    @ResultTransaction
    public Result<UserEntity> withVerifiedEmail(CreateUserDTO dto) {
        return create(dto, true);
    }

    private Result<UserEntity> create(CreateUserDTO dto, boolean emailVerified) {
        UserEntity user = mapper.toEntity(dto);
        user.setEmail(dto.getEmail().strip().toLowerCase(Locale.ROOT));
        user.setIsEmailVerified(emailVerified);
        return guard(() -> Result.ok(repository.insert(user)), UserConstraints.ERRORS)
                .flatMap(stored -> setPassword(stored, dto.getPassword())
                        .flatMap(done -> welcome(stored, dto.getPassword())));
    }

    private Result<Void> setPassword(UserEntity user, @Nullable String password) {
        return password == null ? Result.ok() : setPassword.execute(user.getId(), password);
    }

    /**
     * One link is enough: who uses the one that chooses the password reads the mailbox too.
     */
    private Result<UserEntity> welcome(UserEntity user, @Nullable String password) {
        if (!user.getIsEmailVerified()) {
            if (password == null) {
                links.sendInvitation(user);
            } else {
                links.sendConfirmation(user);
            }
        }
        events.fire(new UserCreated(user.getId()));
        return Result.created(user);
    }
}
