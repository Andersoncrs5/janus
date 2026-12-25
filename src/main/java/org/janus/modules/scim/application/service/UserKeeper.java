package org.janus.modules.scim.application.service;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.in.user.IDeleteUserByIdUseCase;
import org.janus.modules.identity.port.in.user.IProvisionUsersUseCase;
import org.janus.modules.identity.port.in.user.IUpdateUserUseCase;
import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.ProvisionedUser;
import org.janus.modules.scim.domain.resource.Resource;
import org.janus.modules.scim.domain.resource.ResourceSearch;
import org.janus.modules.scim.domain.resource.UserAttributes;
import org.janus.modules.scim.domain.resource.UserProfile;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.modules.scim.port.out.ScimUserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.janus.shared.infrastructure.properties.ScimProperties;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
class UserKeeper implements ResourceKeeper {

    private static final Map<String, Result<Void>> TAKEN = Map.of(
            "uk_scim_users_user_name", Refusals.taken("Another user has this userName"),
            "uk_scim_users_external_id", Refusals.taken("Another user has this externalId"));

    private final ScimUserRepository repository;
    private final IProvisionUsersUseCase users;
    private final IUpdateUserUseCase updateUser;
    private final ISetPasswordUseCase setPassword;
    private final IDeleteUserByIdUseCase deleteUser;
    private final OperatorLimits limits;
    private final ScimProperties properties;
    private final Validator validator;

    @Override
    public ResourceType type() {
        return ResourceType.USER;
    }

    @Override
    public Optional<Found<Resource>> findAll(ResourceSearch search, boolean withValues) {
        return repository.findAll(search, withValues).map(found -> found.map(UserKeeper::toResource));
    }

    @Override
    public Optional<Resource> find(UUID id, boolean withValues) {
        return repository.findById(id, withValues).map(UserKeeper::toResource);
    }

    @Override
    public Optional<Resource> findForUpdate(UUID id) {
        return repository.findByIdForUpdate(id).map(UserKeeper::toResource);
    }

    private static Resource toResource(ProvisionedUser user) {
        return new Resource(ResourceType.USER, user.id(), user.version(), user.createdAt(), user.updatedAt(),
                UserAttributes.of(user));
    }

    @Override
    public Result<UUID> create(Map<String, Object> attributes, Caller operator) {
        return UserAttributes.read(attributes, null)
                .flatMap(profile -> Refusals.check(validator, profile))
                .flatMap(profile -> checkName(profile, null))
                .flatMap(profile -> create(profile, passwordIn(attributes)));
    }

    private Result<UUID> create(UserProfile profile, @Nullable String password) {
        return Refusals.check(validator, new CreateUserDTO(profile.email(), null, profile.fullName(), password))
                .flatMap(dto -> Refusals.translate(users.create(dto, profile.active(), properties.trustedEmails())))
                .flatMap(user -> remember(user.getId(), profile).flatMap(done -> Result.ok(user.getId())));
    }

    private static @Nullable String passwordIn(Map<String, Object> attributes) {
        return (String) attributes.get("password");
    }

    /**
     * The name of a user about whom no system said anything is the e-mail.
     */
    private Result<UserProfile> checkName(UserProfile profile, @Nullable UUID userId) {
        return repository.isNameTaken(profile.userName(), userId)
                ? Refusals.taken("Another user has this userName")
                : Result.ok(profile);
    }

    private Result<Void> remember(UUID userId, UserProfile profile) {
        return guard(() -> {
            repository.remember(userId, profile);
            return Result.ok();
        }, TAKEN);
    }

    @Override
    public Result<Void> change(Resource resource, Map<String, Object> attributes, Caller operator) {
        UUID id = resource.id();
        UserProfile before = UserAttributes.read(resource.attributes(), null).getData();
        String password = passwordIn(attributes);
        return UserAttributes.read(attributes, before)
                .flatMap(after -> Refusals.check(validator, after))
                .flatMap(after -> before.userName().equalsIgnoreCase(after.userName())
                        ? Result.ok(after)
                        : checkName(after, id))
                .flatMap(after -> checkOperator(id, before, after, password, operator)
                        .flatMap(allowed -> Refusals.translate(changeAccount(id, before, after, password)))
                        .flatMap(done -> before.equals(after) ? Result.ok() : remember(id, after)));
    }

    /**
     * To end the access of somebody takes less than to change who gets it.
     */
    private Result<Void> checkOperator(
            UUID id, UserProfile before, UserProfile after, @Nullable String password, Caller operator) {
        boolean changesAccount = password != null
                || !before.email().equalsIgnoreCase(after.email())
                || !Objects.equals(before.fullName(), after.fullName())
                || after.active() && !before.active();
        if (changesAccount) {
            return limits.checkProvisioning(id, operator);
        }
        return before.active() && !after.active() ? limits.checkLockout(id, operator) : Result.ok();
    }

    private Result<Void> changeAccount(UUID id, UserProfile before, UserProfile after, @Nullable String password) {
        Result<?> done = Result.ok();
        if (!Objects.equals(before.fullName(), after.fullName())) {
            done = updateUser.execute(id, new UpdateUserDTO(null, after.fullName()));
        }
        if (done.isSuccess() && !before.email().equalsIgnoreCase(after.email())) {
            done = users.changeEmail(id, after.email(), properties.trustedEmails());
        }
        if (done.isSuccess() && password != null) {
            done = setPassword.execute(id, password);
        }
        if (done.isSuccess() && before.active() != after.active()) {
            done = after.active() ? users.activate(id) : users.deactivate(id);
        }
        return done.isSuccess() ? Result.ok() : done.asFailure();
    }

    @Override
    public Result<Void> delete(Resource before, Caller operator) {
        return limits.checkLockout(before.id(), operator).flatMap(allowed -> deleteUser.execute(before.id()));
    }
}
