package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("LoginJournal")
class LoginJournalTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final UserEntity USER =
            UserEntity.builder().id(UUID.randomUUID()).email("user@janus.org").build();

    @Mock
    LoginAttemptRepository attempts;

    @InjectMocks
    LoginJournal journal;

    @Captor
    ArgumentCaptor<LoginAttemptEntity> attempt;

    private void assertRecorded(UUID userId, boolean success, String reason) {
        verify(attempts).insert(attempt.capture());
        assertThat(attempt.getValue())
                .returns(userId, LoginAttemptEntity::getUserId)
                .returns("user@janus.org", LoginAttemptEntity::getEmailAttempted)
                .returns("10.0.0.7", LoginAttemptEntity::getIpAddress)
                .returns("JUnit", LoginAttemptEntity::getUserAgent)
                .returns(success, LoginAttemptEntity::getSuccess)
                .returns(reason, LoginAttemptEntity::getFailureReason);
    }

    @Test
    @DisplayName("records who logged in, and from where")
    void succeeded() {
        journal.record(USER, CLIENT, Result.ok());

        assertRecorded(USER.getId(), true, null);
    }

    static Stream<Arguments> refusals() {
        return Stream.of(
                argumentSet("with a code", Result.forbidden("wrong").withCode("invalid_code"), "invalid_code"),
                argumentSet("without one", Result.forbidden("no reason"), "other"));
    }

    @ParameterizedTest
    @MethodSource("refusals")
    @DisplayName("records why a user did not get in")
    void refused(Result<?> refusal, String reason) {
        journal.record(USER, CLIENT, refusal);

        assertRecorded(USER.getId(), false, reason);
    }

    @Test
    @DisplayName("records why somebody that it may not know did not get in")
    void failed() {
        journal.failed("user@janus.org", null, CLIENT, "invalid_credentials");

        assertRecorded(null, false, "invalid_credentials");
    }
}
