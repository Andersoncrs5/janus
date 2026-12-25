package org.janus.modules.authentication.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("LoginAttemptRepositoryJdbc")
class LoginAttemptRepositoryJdbcTest extends BaseTest {

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "true, null",
            "false, invalid_credentials",
    })
    @DisplayName("stores who tried to log in, from where and how it ended")
    void inserts(boolean success, String failure) {
        UserEntity user = initUser();
        LoginAttemptEntity attempt = LoginAttemptEntity.builder()
                .userId(user.getId())
                .emailAttempted(user.getEmail())
                .ipAddress("10.0.0.7")
                .userAgent("JUnit")
                .success(success)
                .failureReason(failure)
                .build();

        UUID id = loginAttemptRepository.insert(attempt).getId();

        assertThat(loginAttemptRepository.findById(id)).get()
                .returns(user.getId(), LoginAttemptEntity::getUserId)
                .returns(user.getEmail(), LoginAttemptEntity::getEmailAttempted)
                .returns("10.0.0.7", LoginAttemptEntity::getIpAddress)
                .returns("JUnit", LoginAttemptEntity::getUserAgent)
                .returns(success, LoginAttemptEntity::getSuccess)
                .returns(failure, LoginAttemptEntity::getFailureReason);
    }

    @Test
    @DisplayName("stores an attempt with an e-mail that nobody has, from an unknown place")
    void unknownUser() {
        LoginAttemptEntity attempt = LoginAttemptEntity.builder()
                .emailAttempted("nobody@example.com")
                .success(false)
                .failureReason("invalid_credentials")
                .build();

        UUID id = loginAttemptRepository.insert(attempt).getId();

        assertThat(loginAttemptRepository.findById(id)).get()
                .returns(null, LoginAttemptEntity::getUserId)
                .returns(null, LoginAttemptEntity::getIpAddress)
                .returns(null, LoginAttemptEntity::getUserAgent);
    }

    private void attempt(UserEntity user, String failure) {
        loginAttemptRepository.insert(LoginAttemptEntity.builder().userId(user.getId())
                .emailAttempted(user.getEmail()).success(failure == null).failureReason(failure).build());
    }

    @Test
    @DisplayName("counts the failures of one user after the last login that worked")
    void countsFailures() {
        UserEntity ana = initUser();
        OffsetDateTime before = OffsetDateTime.now().minusHours(1);
        attempt(ana, "invalid_credentials");
        attempt(ana, null);
        assertThat(loginAttemptRepository.countFailuresInARow(ana.getId(), before)).isZero();

        attempt(ana, "invalid_credentials");
        attempt(ana, "mfa_required");
        attempt(ana, "invalid_code");
        attempt(initUser(), "invalid_credentials");

        assertThat(loginAttemptRepository.countFailuresInARow(ana.getId(), before))
                .as("the right password that waits for a code is no failure").isEqualTo(2);
        assertThat(loginAttemptRepository.countFailuresInARow(ana.getId(), OffsetDateTime.now().plusMinutes(1)))
                .isZero();
    }
}
