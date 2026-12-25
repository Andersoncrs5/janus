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

import java.util.function.Consumer;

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
        // One link is enough: who uses the one that chooses the password reads the mailbox too
        return create(dto, true, false, dto.getPassword() == null ? links::sendInvitation : links::sendConfirmation);
    }

    @Override
    @ResultTransaction
    public Result<UserEntity> withVerifiedEmail(CreateUserDTO dto) {
        return create(dto, true, true, links::sendConfirmation);
    }

    @Override
    @ResultTransaction
    public Result<UserEntity> withoutPassword(CreateUserDTO dto, boolean emailVerified) {
        return create(dto, true, emailVerified, links::sendConfirmation);
    }

    @Override
    @ResultTransaction
    public Result<UserEntity> inactive(CreateUserDTO dto, boolean emailVerified) {
        return create(dto, false, emailVerified, silence -> { });
    }

    /**
     * @param sendLink for who has an e-mail that nobody checked
     */
    private Result<UserEntity> create(
            CreateUserDTO dto, boolean active, boolean emailVerified, Consumer<UserEntity> sendLink) {
        UserEntity user = mapper.toEntity(dto);
        user.setEmail(UserEntity.normalizeEmail(dto.getEmail()));
        user.setIsActive(active);
        user.setIsEmailVerified(emailVerified);
        return guard(() -> Result.ok(repository.insert(user)), UserConstraints.ERRORS)
                .flatMap(stored -> setPassword(stored, dto.getPassword())
                        .flatMap(_ -> welcome(stored, sendLink)));
    }

    private Result<Void> setPassword(UserEntity user, @Nullable String password) {
        return password == null ? Result.ok() : setPassword.execute(user.getId(), password);
    }

    private Result<UserEntity> welcome(UserEntity user, Consumer<UserEntity> sendLink) {
        if (!user.getIsEmailVerified()) {
            sendLink.accept(user);
        }
        events.fire(new UserCreated(user.getId()));
        return Result.created(user);
    }
}
