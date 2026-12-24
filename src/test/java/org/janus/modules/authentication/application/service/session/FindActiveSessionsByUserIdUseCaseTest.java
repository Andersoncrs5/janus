package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FindActiveSessionsByUserIdUseCaseTest {

    @Mock
    private SessionRepository repository;

    @InjectMocks
    private FindActiveSessionsByUserIdUseCase useCase;

    private UUID userId;
    private SessionEntity sessionEntity;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();

        sessionEntity = SessionEntity.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .ipAddress("127.0.0.1")
                .userAgent("Mozilla/5.0")
                .isRevoked(false)
                .expiresAt(OffsetDateTime.now().plusHours(1))
                .build();
    }

    @Nested
    @DisplayName("Validation Scenarios")
    class ValidationScenarios {

        @Test
        @DisplayName("Should return 400 Bad Request when userId is null")
        void shouldReturn400WhenUserIdIsNull() {
            Result<List<SessionEntity>> result = useCase.execute(null);

            assertThat(result).isNotNull();
            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getStatus()).isEqualTo(400);
            assertThat(result.getFirstError().contains("User ID cannot be null")).isTrue();
            verifyNoInteractions(repository);
        }
    }

    @Nested
    @DisplayName("Success Scenarios")
    class SuccessScenarios {

        @Test
        @DisplayName("Should return list of active sessions when active sessions exist for user")
        void shouldReturnActiveSessionsWhenFound() {
            List<SessionEntity> activeSessions = List.of(sessionEntity);
            when(repository.findActiveByUserId(userId)).thenReturn(activeSessions);

            Result<List<SessionEntity>> result = useCase.execute(userId);

            assertThat(result).isNotNull();
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.getData()).isNotNull();
            assertThat(result.getData().size()).isEqualTo(1);
            assertThat(result.getData().get(0).getId()).isEqualTo(sessionEntity.getId());

            verify(repository, times(1)).findActiveByUserId(userId);
        }

        @Test
        @DisplayName("Should return empty list when no active sessions exist for user")
        void shouldReturnEmptyListWhenNoActiveSessionsFound() {
            when(repository.findActiveByUserId(userId)).thenReturn(Collections.emptyList());

            Result<List<SessionEntity>> result = useCase.execute(userId);

            assertThat(result).isNotNull();
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.getData()).isNotNull();
            assertThat(result.getData().isEmpty()).isTrue();

            verify(repository, times(1)).findActiveByUserId(userId);
        }
    }
}
