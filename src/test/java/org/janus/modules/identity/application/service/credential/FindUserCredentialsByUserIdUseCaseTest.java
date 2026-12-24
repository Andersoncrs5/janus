package org.janus.modules.identity.application.service.credential;

import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FindUserCredentialsByUserIdUseCaseTest {

    @Mock
    private UserCredentialsRepository repository;

    @InjectMocks
    private FindUserCredentialsByUserIdUseCase service;

    private UUID userId;
    private UserCredentialsEntity entity;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        entity = new UserCredentialsEntity();
        entity.setUserId(userId);
    }

    @Test
    @DisplayName("Should return user credentials successfully when found")
    void shouldReturnUserCredentialsSuccessfullyWhenFound() {
        when(repository.findByUserId(userId)).thenReturn(Optional.of(entity));

        Result<UserCredentialsEntity> result = service.execute(userId);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isNotNull();
        assertThat(result.getData().getUserId()).isEqualTo(userId);
        verify(repository, times(1)).findByUserId(userId);
    }

    @Test
    @DisplayName("Should return 404 not found when user credentials do not exist")
    void shouldReturnNotFoundWhenUserCredentialsDoNotExist() {
        when(repository.findByUserId(userId)).thenReturn(Optional.empty());

        Result<UserCredentialsEntity> result = service.execute(userId);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getFirstError()).isEqualTo("User credentials not found");
        verify(repository, times(1)).findByUserId(userId);
    }
}
