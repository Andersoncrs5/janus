package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.application.dto.session.CreateSessionDTO;
import org.janus.modules.authentication.application.mapper.SessionMapper;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.out.SessionRepository;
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

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreateSessionUseCase")
class CreateSessionUseCaseTest {

    private static final CreateSessionDTO DTO = new CreateSessionDTO(UUID.randomUUID(), "10.0.0.7", "JUnit", 45);

    @Mock
    SessionRepository repository;

    @Spy
    SessionMapper mapper = Mappers.getMapper(SessionMapper.class);

    @InjectMocks
    CreateSessionUseCase useCase;

    @Captor
    ArgumentCaptor<SessionEntity> session;

    @Test
    @DisplayName("opens a session that is not revoked and ends after the requested time")
    void opensSession() {
        SessionEntity stored = new SessionEntity();
        when(repository.insert(any())).thenReturn(stored);

        Result<SessionEntity> result = useCase.execute(DTO);

        assertThat(result.getStatus()).isEqualTo(201);
        assertThat(result.getData()).isSameAs(stored);
        verify(repository).insert(session.capture());
        assertThat(session.getValue())
                .returns(DTO.userId(), SessionEntity::getUserId)
                .returns("10.0.0.7", SessionEntity::getIpAddress)
                .returns("JUnit", SessionEntity::getUserAgent)
                .returns(false, SessionEntity::getIsRevoked);
        assertThat(session.getValue().getExpiresAt())
                .isCloseTo(OffsetDateTime.now().plusMinutes(45), within(1, ChronoUnit.MINUTES));
    }

    @ParameterizedTest
    @CsvSource({"FOREIGN_KEY, fk_sessions_user, 404", "CHECK, ck_sessions_expires_after_created, 400"})
    @DisplayName("translates the violated constraint into the matching status")
    void translatesViolations(DataIntegrityViolationException.Kind kind, String constraint, int status) {
        when(repository.insert(any())).thenThrow(violationOf(kind, constraint));

        assertThat(useCase.execute(DTO).getStatus()).isEqualTo(status);
    }
}
