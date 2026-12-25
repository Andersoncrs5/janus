package org.janus.modules.identity.application.service.credential;

import jakarta.enterprise.event.Event;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.PasswordEncoderPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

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
@DisplayName("SetPasswordUseCase")
class SetPasswordUseCaseTest {

    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();

    @Mock
    UserRepository users;

    @Mock
    UserCredentialsRepository repository;

    @Mock
    PasswordPolicy policy;

    @Mock
    PasswordHistory history;

    @Mock
    PasswordEncoderPort passwordEncoder;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    SetPasswordUseCase useCase;

    @Captor
    ArgumentCaptor<UserCredentialsEntity> credentials;

    @BeforeEach
    void setUp() {
        lenient().when(users.findByIdForUpdate(USER.getId())).thenReturn(Optional.of(USER));
        lenient().when(policy.check("the password", USER)).thenReturn(Result.ok());
        lenient().when(history.check(USER.getId(), "the password")).thenReturn(Result.ok());
        lenient().when(passwordEncoder.encode("the password")).thenReturn("hash");
    }

    @Test
    @DisplayName("stores the hash of the first password")
    void firstPassword() {
        when(repository.findByUserId(USER.getId())).thenReturn(Optional.empty());

        assertThat(useCase.execute(USER.getId(), "the password").isSuccess()).isTrue();

        verify(repository).insert(credentials.capture());
        assertThat(credentials.getValue())
                .returns(USER.getId(), UserCredentialsEntity::getUserId)
                .returns("hash", UserCredentialsEntity::getPasswordHash);
        verify(history).add(USER.getId(), "hash");
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("replaces the password and then tells the others about it")
    void anotherPassword() {
        UserCredentialsEntity current =
                UserCredentialsEntity.builder().userId(USER.getId()).passwordHash("old hash").build();
        when(repository.findByUserId(USER.getId())).thenReturn(Optional.of(current));

        assertThat(useCase.execute(USER.getId(), "the password").isSuccess()).isTrue();

        assertThat(current.getPasswordHash()).isEqualTo("hash");
        InOrder order = inOrder(users, repository, history, events);
        order.verify(users).findByIdForUpdate(USER.getId());
        order.verify(history).check(USER.getId(), "the password");
        order.verify(history).add(USER.getId(), "hash");
        order.verify(repository).save(current);
        order.verify(events).fire(new PasswordChanged(USER.getId()));
        verify(repository, never()).insert(any());
    }

    @Test
    @DisplayName("stores nothing when the password is weak")
    void weakPassword() {
        when(policy.check("the password", USER)).thenReturn(Result.badRequest("weak"));

        assertThat(useCase.execute(USER.getId(), "the password").getError()).isEqualTo("weak");
        verifyNoInteractions(repository, passwordEncoder, events);
    }

    @Test
    @DisplayName("stores nothing when the user had this password before")
    void repeatedPassword() {
        when(history.check(USER.getId(), "the password")).thenReturn(Result.badRequest("used before"));

        assertThat(useCase.execute(USER.getId(), "the password").getError()).isEqualTo("used before");
        verify(history, never()).add(any(), any());
        verifyNoInteractions(repository, passwordEncoder, events);
    }

    @Test
    @DisplayName("needs a user")
    void unknownUser() {
        when(users.findByIdForUpdate(USER.getId())).thenReturn(Optional.empty());

        assertThat(useCase.execute(USER.getId(), "the password"))
                .returns(404, Result::getStatus)
                .returns("User not found", Result::getError);
        verifyNoInteractions(policy, repository, passwordEncoder, events);
    }
}
