package org.janus.modules.authentication.application.service.session;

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

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RevokeSessionByIdUseCase")
class RevokeSessionByIdUseCaseTest {

    private static final UUID SESSION_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();

    @Mock
    SessionRepository repository;

    @InjectMocks
    RevokeSessionByIdUseCase useCase;

    private void given(SessionEntity session) {
        when(repository.findBySessionIdAndUserId(SESSION_ID, USER_ID)).thenReturn(Optional.ofNullable(session));
    }

    @Test
    @DisplayName("revokes a session of the user")
    void revokes() {
        given(SessionEntity.builder().id(SESSION_ID).userId(USER_ID).isRevoked(false).build());

        Result<Void> result = useCase.execute(SESSION_ID, USER_ID);

        assertThat(result.getStatus()).isEqualTo(204);
        InOrder order = inOrder(repository);
        order.verify(repository).findBySessionIdAndUserId(SESSION_ID, USER_ID);
        order.verify(repository).revokeById(SESSION_ID);
    }

    @Test
    @DisplayName("is not found when the session is of someone else or does not exist")
    void unknownSession() {
        given(null);

        assertThat(useCase.execute(SESSION_ID, USER_ID).getStatus()).isEqualTo(404);
        verify(repository, never()).revokeById(any());
    }

    @Test
    @DisplayName("refuses a session that is already revoked")
    void alreadyRevoked() {
        given(SessionEntity.builder().id(SESSION_ID).userId(USER_ID).isRevoked(true).build());

        assertThat(useCase.execute(SESSION_ID, USER_ID).getStatus()).isEqualTo(400);
        verify(repository, never()).revokeById(any());
    }
}
