package org.janus.modules.identity.application.service.user;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Finding a user by the e-mail address")
class FindUserByEmailUseCaseTest {

    @Mock
    private UserRepository repository;

    @InjectMocks
    private FindUserByEmailUseCase useCase;

    private String email;
    private UserEntity userEntity;

    @BeforeEach
    void setUp() {
        email = "user@janus.com";
        userEntity = new UserEntity();
        userEntity.setId(UUID.randomUUID());
        userEntity.setEmail(email);
        userEntity.setUsername("janususer");
        userEntity.setFullName("Janus User");
    }

    @Test
    @DisplayName("Should return user successfully when email exists")
    void shouldReturnUserSuccessfullyWhenEmailExists() {
        when(repository.findByEmail(email)).thenReturn(Optional.of(userEntity));

        Result<UserEntity> result = useCase.execute(email);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isNotNull();
        assertThat(result.getData().getEmail()).isEqualTo(email);
        assertThat(result.getData().getId()).isEqualTo(userEntity.getId());

        verify(repository, times(1)).findByEmail(email);
    }

    @Test
    @DisplayName("Should return not found when email does not exist")
    void shouldReturnNotFoundWhenEmailDoesNotExist() {
        when(repository.findByEmail(email)).thenReturn(Optional.empty());

        Result<UserEntity> result = useCase.execute(email);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getError()).isEqualTo("User not found");

        verify(repository, times(1)).findByEmail(email);
    }
}
