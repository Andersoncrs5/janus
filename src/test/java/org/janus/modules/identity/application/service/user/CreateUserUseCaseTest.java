package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.event.Event;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.application.service.link.EmailLinks;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.UserCreated;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CreateUserUseCase")
class CreateUserUseCaseTest {

    @Mock
    UserRepository repository;

    @Mock
    ISetPasswordUseCase setPassword;

    @Mock
    EmailLinks links;

    @Mock
    Event<DomainEvent> events;

    @Spy
    UserMapper mapper = Mappers.getMapper(UserMapper.class);

    @InjectMocks
    CreateUserUseCase useCase;

    @Captor
    ArgumentCaptor<UserEntity> user;

    private static CreateUserDTO dto(String email) {
        return new CreateUserDTO(email, "janus_user", "Janus User", "the password");
    }

    @Test
    @DisplayName("creates an active user with the e-mail normalized and the password, asks to confirm the e-mail, and then "
            + "tells the others")
    void createsUser() {
        UserEntity stored = UserEntity.builder().id(UUID.randomUUID()).build();
        when(repository.insert(any())).thenReturn(stored);
        when(setPassword.execute(stored.getId(), "the password")).thenReturn(Result.ok());

        Result<UserEntity> result = useCase.execute(dto("  TEST@Janus.org "));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isSameAs(stored);
        InOrder order = inOrder(repository, setPassword, links, events);
        order.verify(repository).insert(user.capture());
        order.verify(setPassword).execute(stored.getId(), "the password");
        order.verify(links).sendConfirmation(stored);
        order.verify(events).fire(new UserCreated(stored.getId()));
        assertThat(user.getValue())
                .returns("test@janus.org", UserEntity::getEmail)
                .returns("janus_user", UserEntity::getUsername)
                .returns("Janus User", UserEntity::getFullName)
                .returns(true, UserEntity::getIsActive)
                .returns(false, UserEntity::getIsEmailVerified);
    }

    @ParameterizedTest(name = "verified: {0}")
    @ValueSource(booleans = {true, false})
    @DisplayName("creates a user who may not log in yet, and sends them no link")
    void inactive(boolean verified) {
        UserEntity stored = UserEntity.builder().id(UUID.randomUUID()).isEmailVerified(verified).build();
        when(repository.insert(any())).thenReturn(stored);

        assertThat(useCase.inactive(new CreateUserDTO("ana@janus.org", null, null, null), verified).getStatus())
                .isEqualTo(201);

        verify(repository).insert(user.capture());
        assertThat(user.getValue())
                .returns(false, UserEntity::getIsActive)
                .returns(verified, UserEntity::getIsEmailVerified);
        verify(events).fire(new UserCreated(stored.getId()));
        verifyNoInteractions(links, setPassword);
    }

    @Test
    @DisplayName("does not create a user whose password is refused")
    void refusedPassword() {
        UserEntity stored = UserEntity.builder().id(UUID.randomUUID()).build();
        when(repository.insert(any())).thenReturn(stored);
        when(setPassword.execute(stored.getId(), "the password")).thenReturn(Result.badRequest("weak"));

        assertThat(useCase.execute(dto("test@janus.org")).getError()).isEqualTo("weak");

        verifyNoInteractions(links, events);
    }

    @ParameterizedTest
    @CsvSource({"uk_users_active_email, Email already exists", "uk_users_active_username, Username already exists"})
    @DisplayName("is a conflict when the e-mail or the username is taken")
    void rejectsTakenValues(String constraint, String message) {
        when(repository.insert(any())).thenThrow(
                violationOf(DataIntegrityViolationException.Kind.UNIQUE, constraint));

        Result<UserEntity> result = useCase.execute(dto("test@janus.org"));

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getError()).isEqualTo(message);
    }

    @Test
    @DisplayName("is a bad request when another rule of the table is broken")
    void rejectsOtherViolations() {
        when(repository.insert(any())).thenThrow(
                violationOf(DataIntegrityViolationException.Kind.CHECK, "ck_users_username_no_spaces"));

        assertThat(useCase.execute(dto("test@janus.org")).getStatus()).isEqualTo(400);
    }

    @Test
    @DisplayName("does not ask to confirm an e-mail that somebody already checked")
    void verified() {
        UserEntity stored = UserEntity.builder().id(UUID.randomUUID()).isEmailVerified(true).build();
        when(repository.insert(any())).thenReturn(stored);
        when(setPassword.execute(stored.getId(), "the password")).thenReturn(Result.ok());

        assertThat(useCase.withVerifiedEmail(dto("test@janus.org")).getData()).isSameAs(stored);

        verify(repository).insert(user.capture());
        assertThat(user.getValue().getIsEmailVerified()).isTrue();
        verifyNoInteractions(links);
        verify(events).fire(new UserCreated(stored.getId()));
    }

    @Test
    @DisplayName("lets a user who was created without a password choose it")
    void withoutPassword() {
        UserEntity stored = UserEntity.builder().id(UUID.randomUUID()).build();
        when(repository.insert(any())).thenReturn(stored);

        Result<UserEntity> result = useCase.execute(new CreateUserDTO("ana@janus.org", null, null, null));

        assertThat(result).returns(201, Result::getStatus).returns(stored, Result::getData);
        InOrder order = inOrder(repository, links, events);
        order.verify(repository).insert(any());
        order.verify(links).sendInvitation(stored);
        order.verify(events).fire(new UserCreated(stored.getId()));
        verifyNoMoreInteractions(links);
        verifyNoInteractions(setPassword);
    }

    @Test
    @DisplayName("sends nothing to who needs no password and no confirmation")
    void verifiedWithoutPassword() {
        UserEntity stored = UserEntity.builder().id(UUID.randomUUID()).isEmailVerified(true).build();
        when(repository.insert(any())).thenReturn(stored);

        assertThat(useCase.withVerifiedEmail(new CreateUserDTO("ana@janus.org", null, null, null)).isSuccess()).isTrue();

        verifyNoInteractions(links, setPassword);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("asks who logs in with something else for no password, only to confirm an e-mail that nobody checked")
    void logsInWithSomethingElse(boolean emailVerified) {
        UserEntity stored = UserEntity.builder().id(UUID.randomUUID()).isEmailVerified(emailVerified).build();
        when(repository.insert(any())).thenReturn(stored);

        assertThat(useCase.withoutPassword(new CreateUserDTO("ana@janus.org", null, "Ana", null), emailVerified))
                .returns(201, Result::getStatus)
                .returns(stored, Result::getData);

        verify(repository).insert(user.capture());
        assertThat(user.getValue().getIsEmailVerified()).isEqualTo(emailVerified);
        verify(links, times(emailVerified ? 0 : 1)).sendConfirmation(stored);
        verifyNoMoreInteractions(links);
        verify(events).fire(new UserCreated(stored.getId()));
    }
}
