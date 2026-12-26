package org.janus.modules.identity.adapter.in.messaging;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IAdministerUsersUseCase;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.shared.domain.command.CommandHandler;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.RecordComponent;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Commands about users")
class UserCommandsTest {

    private static final Caller SHOP =
            Caller.builder().type(Caller.Type.APPLICATION).applicationId(UUID.randomUUID()).build();
    private static final UserEntity ANA = UserEntity.builder().id(UUID.randomUUID()).build();

    @Mock
    ICreateUserUseCase createUser;

    @Mock
    IAdministerUsersUseCase administration;

    @InjectMocks
    UserCommands commands;

    @Captor
    ArgumentCaptor<CreateUserDTO> created;

    private Result<UUID> run(String type, Object data) {
        return commands.handlers().stream()
                .filter(handler -> handler.type().equals(type))
                .findFirst().orElseThrow()
                .handle(data, SHOP);
    }

    @Test
    @DisplayName("need the same permissions as in the API")
    void permissions() {
        assertThat(commands.handlers()).extracting(CommandHandler::type, CommandHandler::permission)
                .containsExactlyInAnyOrder(
                        tuple("user.create", "users:create"),
                        tuple("user.activate", "users:update"),
                        tuple("user.deactivate", "users:update"),
                        tuple("user.delete", "users:delete"));
    }

    @Test
    @DisplayName("create a user without a password, who chooses one with the link in an e-mail")
    void create() {
        when(createUser.execute(any())).thenReturn(Result.created(ANA));

        assertThat(run("user.create", new UserCommands.NewUser("ana@example.org", "ana", "Ana Souza"))
                .getData()).isEqualTo(ANA.getId());

        verify(createUser).execute(created.capture());
        assertThat(created.getValue())
                .returns("ana@example.org", CreateUserDTO::getEmail)
                .returns("ana", CreateUserDTO::getUsername)
                .returns("Ana Souza", CreateUserDTO::getFullName)
                .returns(null, CreateUserDTO::getPassword);
    }

    @Test
    @DisplayName("turn users on and off and delete them, in the name of who sent the command")
    void administer() {
        when(administration.activate(ANA.getId(), SHOP)).thenReturn(Result.ok(ANA));
        when(administration.deactivate(ANA.getId(), SHOP)).thenReturn(Result.ok(ANA));
        when(administration.delete(ANA.getId(), SHOP)).thenReturn(Result.noContent());
        UserCommands.ExistingUser ana = new UserCommands.ExistingUser(ANA.getId());

        for (String type : List.of("user.activate", "user.deactivate", "user.delete")) {
            assertThat(run(type, ana).getData()).as(type).isEqualTo(ANA.getId());
        }

        InOrder order = inOrder(administration);
        order.verify(administration).activate(ANA.getId(), SHOP);
        order.verify(administration).deactivate(ANA.getId(), SHOP);
        order.verify(administration).delete(ANA.getId(), SHOP);
    }

    @Test
    @DisplayName("say why something cannot be done")
    void refused() {
        when(createUser.execute(any())).thenReturn(Result.conflict("The e-mail is in use"));

        assertThat(run("user.create", new UserCommands.NewUser("ana@example.org", null, null)))
                .returns(409, Result::getStatus)
                .returns("The e-mail is in use", Result::getError);
    }

    @Test
    @DisplayName("have no place for a password, which Kafka would keep")
    void password() {
        assertThat(UserCommands.NewUser.class.getRecordComponents()).extracting(RecordComponent::getName)
                .containsExactly("email", "username", "fullName");
    }

    static Stream<Arguments> invalid() {
        return Stream.of(
                argumentSet("no e-mail", new UserCommands.NewUser(null, null, null), "email"),
                argumentSet("something that is no e-mail",
                        new UserCommands.NewUser("ana", null, null), "email"),
                argumentSet("no user", new UserCommands.ExistingUser(null), "userId"));
    }

    @ParameterizedTest
    @MethodSource("invalid")
    @DisplayName("do not take")
    void validates(Object data, String field) {
        try (ValidatorFactory validators = Validation.buildDefaultValidatorFactory()) {
            assertThat(validators.getValidator().validate(data))
                    .extracting(violation -> violation.getPropertyPath().toString())
                    .containsExactly(field);
        }
    }
}
