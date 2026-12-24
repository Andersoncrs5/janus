package org.janus.modules.authentication.application.service.refreshtoken;

import org.janus.modules.authentication.application.dto.refreshtoken.CreateRefreshTokenDTO;
import org.janus.modules.authentication.application.mapper.RefreshTokenMapper;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.JwtProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mapstruct.factory.Mappers;
import org.mockito.Answers;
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
@DisplayName("CreateRefreshTokenUseCase")
class CreateRefreshTokenUseCaseTest {

    private static final CreateRefreshTokenDTO DTO = new CreateRefreshTokenDTO(UUID.randomUUID(), UUID.randomUUID());

    @Mock
    RefreshTokenRepository repository;

    @Spy
    RefreshTokenMapper mapper = Mappers.getMapper(RefreshTokenMapper.class);

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    JwtProperties properties;

    @InjectMocks
    CreateRefreshTokenUseCase useCase;

    @Captor
    ArgumentCaptor<RefreshTokenEntity> token;

    @Test
    @DisplayName("creates an unused token bound to the session and to the user")
    void createsToken() {
        when(properties.exp().refresh()).thenReturn(30L);
        when(repository.insert(any())).thenAnswer(call -> call.getArgument(0));

        Result<RefreshTokenEntity> result = useCase.execute(DTO);

        assertThat(result.getStatus()).isEqualTo(201);
        verify(repository).insert(token.capture());
        assertThat(token.getValue())
                .returns(DTO.sessionId(), RefreshTokenEntity::getSessionId)
                .returns(DTO.userId(), RefreshTokenEntity::getUserId)
                .returns(false, RefreshTokenEntity::getIsUsed)
                .returns(false, RefreshTokenEntity::getIsRevoked);
        assertThat(token.getValue().getTokenHash()).isNotBlank();
        assertThat(token.getValue().getExpiresAt())
                .isCloseTo(OffsetDateTime.now().plusMinutes(30), within(1, ChronoUnit.MINUTES));
    }

    @ParameterizedTest
    @CsvSource({
            "FOREIGN_KEY, fk_refresh_tokens_session, 404",
            "FOREIGN_KEY, fk_refresh_tokens_user, 404",
            "UNIQUE, uk_refresh_tokens_token_hash, 409",
            "CHECK, ck_refresh_tokens_version, 400",
    })
    @DisplayName("translates the violated constraint into the matching status")
    void translatesViolations(DataIntegrityViolationException.Kind kind, String constraint, int status) {
        when(repository.insert(any())).thenThrow(violationOf(kind, constraint));

        assertThat(useCase.execute(DTO).getStatus()).isEqualTo(status);
    }
}
