package org.janus.modules.identity.application.service.user;

import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.in.user.IChangeEmailUseCase;
import org.janus.modules.identity.port.in.user.IDeleteUserByIdUseCase;
import org.janus.modules.identity.port.in.user.IUpdateUserUseCase;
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

import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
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
    UserActivation activation;

    @Mock
    IUpdateUserUseCase updateUser;

    @Mock
    IDeleteUserByIdUseCase deleteUser;

    @Mock
    ISetPasswordUseCase setPassword;

    @Mock
    IChangeEmailUseCase changeEmail;

    @InjectMocks
    AdministerUsersUseCase useCase;

    private final UserEntity user = UserEntity.builder().id(USER).isActive(true).build();

    @BeforeEach
    void setUp() {
        lenient().when(limits.checkUser(USER, OPERATOR)).thenReturn(Result.ok());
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
        verifyNoInteractions(activation, updateUser, deleteUser, setPassword, changeEmail);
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
    @DisplayName("lets a user log in and stops them, after looking at the limits")
    void activation() {
        when(activation.change(USER, true)).thenReturn(Result.ok(user));
        when(activation.change(USER, false)).thenReturn(Result.ok(user));

        assertThat(useCase.activate(USER, OPERATOR).getData()).isSameAs(user);
        assertThat(useCase.deactivate(USER, OPERATOR).getData()).isSameAs(user);

        InOrder order = inOrder(limits, activation);
        order.verify(limits).checkUser(USER, OPERATOR);
        order.verify(activation).change(USER, true);
        order.verify(limits).checkUser(USER, OPERATOR);
        order.verify(activation).change(USER, false);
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
        verifyNoInteractions(limits, activation, setPassword);
    }
}
