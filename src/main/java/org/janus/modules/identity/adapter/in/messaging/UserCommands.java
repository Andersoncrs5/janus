package org.janus.modules.identity.adapter.in.messaging;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IAdministerUsersUseCase;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.shared.domain.command.CommandHandler;
import org.janus.shared.domain.command.Commands;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.validations.NullOrNotBlank;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What applications ask for about users in messages.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class UserCommands implements Commands {

    private final ICreateUserUseCase createUser;
    private final IAdministerUsersUseCase administration;

    /**
     * A user who chooses a password with the link in an e-mail.
     *
     * @param unknown refuses the rest, because a password would stay in Kafka
     */
    record NewUser(
            @NotBlank @Email @Size(max = 320) String email,
            @Pattern(regexp = "\\S+", message = "must not be empty or have spaces") @Size(max = 100) String username,
            @NullOrNotBlank @Size(max = 150) String fullName,
            @JsonAnySetter @Size(max = 0, message = "must have no other fields") Map<String, Object> unknown
    ) {
    }

    record ExistingUser(@NotNull UUID userId) {
    }

    @Override
    public List<CommandHandler<?>> handlers() {
        return List.of(
                new CommandHandler<>("user.create", "users:create", NewUser.class, (user, _) -> create(user)),
                new CommandHandler<>("user.activate", "users:update", ExistingUser.class, (user, caller) ->
                        administration.activate(user.userId(), caller).withData(user.userId())),
                new CommandHandler<>("user.deactivate", "users:update", ExistingUser.class, (user, caller) ->
                        administration.deactivate(user.userId(), caller).withData(user.userId())),
                new CommandHandler<>("user.delete", "users:delete", ExistingUser.class, (user, caller) ->
                        administration.delete(user.userId(), caller).withData(user.userId())));
    }

    private Result<UUID> create(NewUser user) {
        return createUser.execute(new CreateUserDTO(user.email(), user.username(), user.fullName(), null))
                .map(UserEntity::getId);
    }
}
