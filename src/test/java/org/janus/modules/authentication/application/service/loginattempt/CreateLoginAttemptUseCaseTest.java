package org.janus.modules.authentication.application.service.loginattempt;

import org.janus.modules.authentication.application.dto.loginattempt.CreateLoginAttemptDTO;
import org.janus.modules.authentication.application.mapper.LoginAttemptMapper;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreateLoginAttemptUseCase")
class CreateLoginAttemptUseCaseTest {

    private static final UUID USER_ID = UUID.randomUUID();

    @Mock
    LoginAttemptRepository repository;

    @Spy
    LoginAttemptMapper mapper = Mappers.getMapper(LoginAttemptMapper.class);

    @InjectMocks
    CreateLoginAttemptUseCase useCase;

    @Captor
    ArgumentCaptor<LoginAttemptEntity> attempt;

    private static CreateLoginAttemptDTO attemptOf(String email) {
        return new CreateLoginAttemptDTO(email, "10.0.0.7", "JUnit", false, "Wrong password");
    }

    @Test
    @DisplayName("records who tried, from where and why it failed, with the e-mail normalized")
    void recordsAttempt() {
        LoginAttemptEntity stored = new LoginAttemptEntity();
        when(repository.insert(any())).thenReturn(stored);

        Result<LoginAttemptEntity> result = useCase.execute(attemptOf("  USER@Example.com "), USER_ID);

        assertThat(result.getStatus()).isEqualTo(201);
        assertThat(result.getData()).isSameAs(stored);
        verify(repository).insert(attempt.capture());
        assertThat(attempt.getValue())
                .returns(USER_ID, LoginAttemptEntity::getUserId)
                .returns("user@example.com", LoginAttemptEntity::getEmailAttempted)
                .returns("10.0.0.7", LoginAttemptEntity::getIpAddress)
                .returns("JUnit", LoginAttemptEntity::getUserAgent)
                .returns(false, LoginAttemptEntity::getSuccess)
                .returns("Wrong password", LoginAttemptEntity::getFailureReason);
    }

    @Test
    @DisplayName("accepts an attempt without e-mail")
    void acceptsMissingEmail() {
        when(repository.insert(any())).thenAnswer(call -> call.getArgument(0));

        Result<LoginAttemptEntity> result = useCase.execute(attemptOf(null), USER_ID);

        assertThat(result.getData().getEmailAttempted()).isNull();
    }

    @ParameterizedTest
    @CsvSource({
            "FOREIGN_KEY, fk_login_attempts_user, 404",
            "CHECK, ck_login_attempts_identifier_required, 400",
            "CHECK, ck_login_attempts_ip_not_empty, 400",
    })
    @DisplayName("translates the violated constraint into the matching status")
    void translatesViolations(DataIntegrityViolationException.Kind kind, String constraint, int status) {
        when(repository.insert(any())).thenThrow(violationOf(kind, constraint));

        assertThat(useCase.execute(attemptOf("user@example.com"), USER_ID).getStatus()).isEqualTo(status);
    }
}
