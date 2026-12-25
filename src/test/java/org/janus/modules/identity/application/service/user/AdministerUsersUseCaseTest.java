package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.event.Event;
import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.UserActivated;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.in.user.IChangeEmailUseCase;
import org.janus.modules.identity.port.in.user.IDeleteUserByIdUseCase;
import org.janus.modules.identity.port.in.user.IUpdateUserUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AdministerUsersUseCase")
class AdministerUsersUseCaseTest {

    private static final UUID USER = UUID.randomUUID();
    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final UpdateUserDTO CHANGE = new UpdateUserDTO("new_name", null);

    @Mock
    OperatorLimits limits;

    @Mock
    UserRepository repository;

    @Mock
    IUpdateUserUseCase updateUser;

    @Mock
    IDeleteUserByIdUseCase deleteUser;

    @Mock
    ISetPasswordUseCase setPassword;

    @Mock
    IChangeEmailUseCase changeEmail;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    AdministerUsersUseCase useCase;

    private final UserEntity user = UserEntity.builder().id(USER).isActive(true).build();

    @BeforeEach
    void setUp() {
        lenient().when(limits.checkUser(USER, OPERATOR)).thenReturn(Result.ok());
        lenient().when(repository.findByIdForUpdate(USER)).thenReturn(Optional.of(user));
    }

    static Stream<Named<Function<AdministerUsersUseCase, Result<?>>>> operations() {
        return Stream.of(
                Named.of("update", useCase -> useCase.update(USER, CHANGE, OPERATOR)),
                Named.of("delete", useCase -> useCase.delete(USER, OPERATOR)),
                Named.of("activate", useCase -> useCase.activate(USER, OPERATOR)),
                Named.of("deactivate", useCase -> useCase.deactivate(USER, OPERATOR)),
                Named.of("setPassword", useCase -> useCase.setPassword(USER, "the password", OPERATOR)),
                Named.of("changeEmail", useCase -> useCase.changeEmail(USER, "new@janus.org", OPERATOR)));
    }

    @ParameterizedTest
    @MethodSource("operations")
    @DisplayName("does nothing to a user whom the operator may not manage")
    void refuses(Function<AdministerUsersUseCase, Result<?>> operation) {
        when(limits.checkUser(USER, OPERATOR)).thenReturn(Result.forbidden("no"));

        assertThat(operation.apply(useCase))
                .returns(403, Result::getStatus)
                .returns("no", Result::getError);
        verifyNoInteractions(repository, updateUser, deleteUser, setPassword, changeEmail, events);
    }

    @Test
    @DisplayName("updates, deletes and sets the password and the e-mail of a user after looking at the limits")
    void delegates() {
        when(updateUser.execute(USER, CHANGE)).thenReturn(Result.ok(user));
        when(setPassword.execute(USER, "the password")).thenReturn(Result.ok());
        when(changeEmail.execute(USER, "new@janus.org")).thenReturn(Result.accepted());
        when(deleteUser.execute(USER)).thenReturn(Result.ok());

        assertThat(useCase.update(USER, CHANGE, OPERATOR).getData()).isSameAs(user);
        assertThat(useCase.setPassword(USER, "the password", OPERATOR).isSuccess()).isTrue();
        assertThat(useCase.changeEmail(USER, "new@janus.org", OPERATOR).getStatus()).isEqualTo(202);
        assertThat(useCase.delete(USER, OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(limits, updateUser, setPassword, changeEmail, deleteUser);
        order.verify(limits).checkUser(USER, OPERATOR);
        order.verify(updateUser).execute(USER, CHANGE);
        order.verify(limits).checkUser(USER, OPERATOR);
        order.verify(setPassword).execute(USER, "the password");
        order.verify(limits).checkUser(USER, OPERATOR);
        order.verify(changeEmail).execute(USER, "new@janus.org");
        order.verify(limits).checkUser(USER, OPERATOR);
        order.verify(deleteUser).execute(USER);
    }

    @Test
    @DisplayName("deactivates a user and then tells the others")
    void deactivates() {
        assertThat(useCase.deactivate(USER, OPERATOR).isSuccess()).isTrue();

        assertThat(user.getIsActive()).isFalse();
        InOrder order = inOrder(repository, events);
        order.verify(repository).save(user);
        order.verify(events).fire(new UserDeactivated(USER));
    }

    @Test
    @DisplayName("activates a user again")
    void activates() {
        user.setIsActive(false);

        assertThat(useCase.activate(USER, OPERATOR).isSuccess()).isTrue();

        assertThat(user.getIsActive()).isTrue();
        InOrder order = inOrder(repository, events);
        order.verify(repository).save(user);
        order.verify(events).fire(new UserActivated(USER));
    }

    @Test
    @DisplayName("changes nothing in a user who is already as asked")
    void unchanged() {
        assertThat(useCase.activate(USER, OPERATOR).getData()).isSameAs(user);

        verify(repository, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("has nothing to activate when there is no such user")
    void unknownUser() {
        when(repository.findByIdForUpdate(USER)).thenReturn(Optional.empty());

        assertThat(useCase.activate(USER, OPERATOR)).returns(404, Result::getStatus);
        assertThat(useCase.deactivate(USER, OPERATOR)).returns(404, Result::getStatus);
        verify(repository, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("does not let operators lock themselves out, nor change their password without the current one")
    void themselves() {
        assertThat(useCase.deactivate(OPERATOR.userId(), OPERATOR))
                .returns(403, Result::getStatus)
                .returns("You cannot deactivate your own account", Result::getError);
        assertThat(useCase.setPassword(OPERATOR.userId(), "the password", OPERATOR))
                .returns(403, Result::getStatus)
                .returns("Change your own password with the current one", Result::getError);
        verifyNoInteractions(limits, repository, setPassword, events);
    }
}
