package org.janus.modules.identity.application.service.credential;

import org.janus.modules.identity.application.dto.credential.CreateUserCredentialsDTO;
import org.janus.modules.identity.application.mapper.UserCredentialsMapper;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.shared.domain.enums.PasswordAlgorithmEnum;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.PasswordEncoderPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreateUserCredentialsUseCaseTest {

    @Mock
    private UserCredentialsRepository repository;

    @Mock
    private UserCredentialsMapper mapper;

    @Mock
    private PasswordEncoderPort passwordEncoder;

    @InjectMocks
    private CreateUserCredentialsUseCase useCase;

    private UUID userId;
    private CreateUserCredentialsDTO dto;
    private UserCredentialsEntity entity;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        dto = new CreateUserCredentialsDTO("rawPassword123", PasswordAlgorithmEnum.ARGON2ID);
        entity = new UserCredentialsEntity();
    }

    @Test
    @DisplayName("Should create user credential successfully when valid data is provided")
    void shouldCreateUserCredentialSuccessfully() {
        String rawPassword = "rawPassword123";
        String hashedPassword = "$argon2id$v=19$m=65536,t=2,p=1$hashedPassword";

        when(mapper.toEntity(dto)).thenReturn(entity);
        when(passwordEncoder.encode(rawPassword)).thenReturn(hashedPassword);
        when(repository.insert(any(UserCredentialsEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Result<UserCredentialsEntity> result = useCase.execute(dto, userId);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isNotNull();
        assertThat(result.getData().getUserId()).isEqualTo(userId);
        assertThat(result.getData().getPasswordHash()).isEqualTo(hashedPassword);
        assertThat(result.getData().getAlgorithm()).isEqualTo(PasswordAlgorithmEnum.ARGON2ID.getValue());

        verify(mapper, times(1)).toEntity(dto);
        verify(passwordEncoder, times(1)).encode(rawPassword);
        verify(repository, times(1)).insert(entity);
    }

    @Test
    @DisplayName("Should return 409 conflict when user already has a credential")
    void shouldReturnConflictWhenUserAlreadyHasCredential() {
        when(mapper.toEntity(dto)).thenReturn(entity);
        when(passwordEncoder.encode(any())).thenReturn("hashedPassword");

        DataIntegrityViolationException exception = violationOf(DataIntegrityViolationException.Kind.UNIQUE, "uk_user_credentials_active");
        when(repository.insert(any())).thenThrow(exception);

        Result<UserCredentialsEntity> result = useCase.execute(dto, userId);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getFirstError()).isEqualTo("User already have one credential");
        verify(repository, times(1)).insert(any());
    }

    @Test
    @DisplayName("Should return 404 not found when user does not exist")
    void shouldReturnNotFoundWhenUserDoesNotExist() {
        when(mapper.toEntity(dto)).thenReturn(entity);
        when(passwordEncoder.encode(any())).thenReturn("hashedPassword");

        DataIntegrityViolationException exception = violationOf(DataIntegrityViolationException.Kind.FOREIGN_KEY, "fk_user_credentials_user");
        when(repository.insert(any())).thenThrow(exception);

        Result<UserCredentialsEntity> result = useCase.execute(dto, userId);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getFirstError()).isEqualTo("User not found");
        verify(repository, times(1)).insert(any());
    }

}
