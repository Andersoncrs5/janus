package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.service.link.ConfirmedEmails;
import org.janus.modules.identity.application.service.link.EmailLinks;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.modules.identity.port.in.user.IProvisionUsersUseCase;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ProvisionUsersUseCase implements IProvisionUsersUseCase {

    private final ICreateUserUseCase createUser;
    private final UserActivation activation;
    private final UserRepository repository;
    private final UserCredentialsRepository credentials;
    private final ConfirmedEmails emails;
    private final EmailLinks links;

    @Override
    @ResultTransaction
    public Result<UserEntity> create(CreateUserDTO dto, boolean active, boolean emailVerified) {
        if (!active) {
            return createUser.inactive(dto, emailVerified);
        }
        return emailVerified ? createUser.withVerifiedEmail(dto) : createUser.execute(dto);
    }

    @Override
    @ResultTransaction
    public Result<UserEntity> changeEmail(UUID userId, String email, boolean verified) {
        UserEntity user = repository.findByIdForUpdate(userId).orElse(null);
        if (user == null) {
            return Result.notFound("User not found");
        }
        String address = UserEntity.normalizeEmail(email);
        return address.equals(user.getEmail())
                ? Result.ok(user)
                : emails.change(user, address, verified).onSuccess(this::sendMissingLink);
    }

    @Override
    @ResultTransaction
    public Result<UserEntity> activate(UUID userId) {
        UserEntity user = repository.findByIdForUpdate(userId).orElse(null);
        return user != null && user.getIsActive()
                ? Result.ok(user)
                : activation.change(userId, true).onSuccess(this::sendMissingLink);
    }

    @Override
    @ResultTransaction
    public Result<UserEntity> deactivate(UUID userId) {
        return activation.change(userId, false);
    }

    /**
     * One link is enough: who uses the one that chooses the password reads the mailbox too.
     */
    private void sendMissingLink(UserEntity user) {
        if (!user.getIsActive() || user.getIsEmailVerified()) {
            return;
        }
        if (credentials.findByUserId(user.getId()).isPresent()) {
            links.sendConfirmation(user);
        } else {
            links.sendInvitation(user);
        }
    }
}
