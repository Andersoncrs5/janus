package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.application.dto.session.RefreshSessionDTO;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RefreshSessionUseCase")
class RefreshSessionUseCaseTest {

    private static final RefreshSessionDTO DTO = new RefreshSessionDTO(UUID.randomUUID(), UUID.randomUUID(), 30L);

    @Mock
    SessionRepository repository;

    @InjectMocks
    RefreshSessionUseCase useCase;

    private static SessionEntity session(boolean revoked) {
        return SessionEntity.builder()
                .id(DTO.sessionId())
                .userId(DTO.userId())
                .isRevoked(revoked)
                .expiresAt(OffsetDateTime.now().plusHours(1))
                .build();
    }

    @Test
    @DisplayName("extends the session and saves it")
    void extendsSession() {
        SessionEntity session = session(false);
        OffsetDateTime before = session.getExpiresAt();
        when(repository.findBySessionIdAndUserId(DTO.sessionId(), DTO.userId())).thenReturn(Optional.of(session));
        when(repository.save(session)).thenReturn(session);

        Result<SessionEntity> result = useCase.execute(DTO);

        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(result.getData().getExpiresAt()).isEqualTo(before.plusMinutes(30));
        InOrder order = inOrder(repository);
        order.verify(repository).findBySessionIdAndUserId(DTO.sessionId(), DTO.userId());
        order.verify(repository).save(session);
    }

    @Test
    @DisplayName("is not found when the session is of someone else or does not exist")
    void unknownSession() {
        when(repository.findBySessionIdAndUserId(any(), any())).thenReturn(Optional.empty());

        assertThat(useCase.execute(DTO).getStatus()).isEqualTo(404);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("does not bring a revoked session back")
    void revokedSession() {
        when(repository.findBySessionIdAndUserId(any(), any())).thenReturn(Optional.of(session(true)));

        assertThat(useCase.execute(DTO).getStatus()).isEqualTo(400);
        verify(repository, never()).save(any());
    }
}
