package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RevokeAllUserSessionsUseCase")
class RevokeAllUserSessionsUseCaseTest {

    @Mock
    SessionRepository repository;

    @InjectMocks
    RevokeAllUserSessionsUseCase useCase;

    @ParameterizedTest
    @ValueSource(ints = {0, 3})
    @DisplayName("revokes the sessions of the user and tells how many were open")
    void revokesAll(int open) {
        UUID userId = UUID.randomUUID();
        when(repository.revokeAllByUserId(userId)).thenReturn(open);

        Result<Integer> result = useCase.execute(userId);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isEqualTo(open);
        verify(repository).revokeAllByUserId(userId);
        verifyNoMoreInteractions(repository);
    }
}
