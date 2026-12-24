package org.janus.modules.identity.application.service.user;

import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreateUserUseCase")
class CreateUserUseCaseTest {

    @Mock
    UserRepository repository;

    @Spy
    UserMapper mapper = Mappers.getMapper(UserMapper.class);

    @InjectMocks
    CreateUserUseCase useCase;

    @Captor
    ArgumentCaptor<UserEntity> user;

    private static CreateUserDTO dto(String email) {
        return new CreateUserDTO(email, "janus_user", "Janus User", "irrelevant here");
    }

    @Test
    @DisplayName("creates an active user with the e-mail normalized")
    void createsUser() {
        UserEntity stored = new UserEntity();
        when(repository.insert(any())).thenReturn(stored);

        Result<UserEntity> result = useCase.execute(dto("  TEST@Janus.org "));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isSameAs(stored);
        verify(repository).insert(user.capture());
        assertThat(user.getValue())
                .returns("test@janus.org", UserEntity::getEmail)
                .returns("janus_user", UserEntity::getUsername)
                .returns("Janus User", UserEntity::getFullName)
                .returns(true, UserEntity::getIsActive)
                .returns(false, UserEntity::getIsEmailVerified);
    }

    @ParameterizedTest
    @CsvSource({"uk_users_active_email, Email already exists", "uk_users_active_username, Username already exists"})
    @DisplayName("is a conflict when the e-mail or the username is taken")
    void rejectsTakenValues(String constraint, String message) {
        when(repository.insert(any())).thenThrow(
                violationOf(DataIntegrityViolationException.Kind.UNIQUE, constraint));

        Result<UserEntity> result = useCase.execute(dto("test@janus.org"));

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getErrors()).containsExactly(message);
    }

    @Test
    @DisplayName("is a bad request when another rule of the table is broken")
    void rejectsOtherViolations() {
        when(repository.insert(any())).thenThrow(
                violationOf(DataIntegrityViolationException.Kind.CHECK, "ck_users_username_no_spaces"));

        assertThat(useCase.execute(dto("test@janus.org")).getStatus()).isEqualTo(400);
    }
}
