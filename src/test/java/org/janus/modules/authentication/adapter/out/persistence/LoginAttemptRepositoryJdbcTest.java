package org.janus.modules.authentication.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
public class LoginAttemptRepositoryJdbcTest extends BaseTest {
    @Nested
    class Insert {

        @Test
        void shouldInsertSuccessfulLoginAttempt() {
            UserEntity user = initUser();
            LoginAttemptEntity attempt = createSampleLoginAttempt(user.getId(), user.getEmail(), true);
            attempt.setFailureReason(null);
            LoginAttemptEntity saved = loginAttemptRepository.insert(attempt);
            assertThat(saved.getSuccess()).isTrue();
            assertThat(saved.getFailureReason()).isNull();
        }

        @Test
        void shouldInsertFailedLoginAttemptWithFailureReason() {
            UserEntity user = initUser();
            LoginAttemptEntity attempt = createSampleLoginAttempt(user.getId(), user.getEmail(), false);
            attempt.setFailureReason("INVALID_CREDENTIALS");
            LoginAttemptEntity saved = loginAttemptRepository.insert(attempt);
            assertThat(saved.getSuccess()).isFalse();
            assertThat(saved.getFailureReason()).isEqualTo("INVALID_CREDENTIALS");
        }
    }

    @Nested
    class CountFailedAttemptsByUserId {
        @Test
        void shouldCountOnlyFailedAttemptsForUser() {
            UserEntity user = initUser();
            insertAttempt(user.getId(), user.getEmail(), false);
            insertAttempt(user.getId(), user.getEmail(), false);
            insertAttempt(user.getId(), user.getEmail(), true);
            UserEntity otherUser = initUser();
            insertAttempt(otherUser.getId(), otherUser.getEmail(), false);
            long count = loginAttemptRepository.countFailedAttemptsByUserId(user.getId(), OffsetDateTime.now().minusMinutes(5));
            assertThat(count).isEqualTo(2);
        }

        @Test
        void shouldReturnZeroWhenUserHasNoFailedAttempts() {
            UserEntity user = initUser();
            insertAttempt(user.getId(), user.getEmail(), true);
            long count = loginAttemptRepository.countFailedAttemptsByUserId(user.getId(), OffsetDateTime.now().minusMinutes(5));
            assertThat(count).isZero();
        }

        @Test
        void shouldCountOnlyAttemptsAfterSince() {
            UserEntity user = initUser();
            LoginAttemptEntity oldAttempt = createSampleLoginAttempt(user.getId(), user.getEmail(), false);
            oldAttempt.setCreatedAt(OffsetDateTime.now().minusHours(2));
            loginAttemptRepository.insert(oldAttempt);
            insertAttempt(user.getId(), user.getEmail(), false);
            long count = loginAttemptRepository.countFailedAttemptsByUserId(user.getId(), OffsetDateTime.now().minusMinutes(30));
            assertThat(count).isEqualTo(1);
        }
    }

    @Nested
    class CountFailedAttemptsByIpAddress {
        @Test
        void shouldCountFailedAttemptsForIpAddress() {
            UserEntity user = initUser();
            insertAttempt(user.getId(), user.getEmail(), false, "192.168.1.100");
            insertAttempt(user.getId(), user.getEmail(), false, "192.168.1.100");
            insertAttempt(user.getId(), user.getEmail(), true, "192.168.1.100");
            insertAttempt(user.getId(), user.getEmail(), false, "10.0.0.1");
            long count = loginAttemptRepository.countFailedAttemptsByIpAddress("192.168.1.100", OffsetDateTime.now().minusMinutes(5));
            assertThat(count).isEqualTo(2);
        }

        @Test
        void shouldReturnZeroForBlankIpAddress() {
            long count = loginAttemptRepository.countFailedAttemptsByIpAddress(" ", OffsetDateTime.now().minusMinutes(5));
            assertThat(count).isZero();
        }

        @Test
        void shouldReturnZeroForNullIpAddress() {
            long count = loginAttemptRepository.countFailedAttemptsByIpAddress(null, OffsetDateTime.now().minusMinutes(5));
            assertThat(count).isZero();
        }
    }

    @Nested
    class CountFailedAttemptsByEmail {
        @Test
        void shouldCountFailedAttemptsIgnoringEmailCase() {
            UserEntity user = initUser();
            insertAttempt(user.getId(), user.getEmail().toLowerCase(), false);
            long count = loginAttemptRepository.countFailedAttemptsByEmail(user.getEmail().toUpperCase(), OffsetDateTime.now().minusMinutes(5));
            assertThat(count).isEqualTo(1);
        }

        @Test
        void shouldReturnZeroWhenEmailHasNoFailedAttempts() {
            UserEntity user = initUser();
            insertAttempt(user.getId(), user.getEmail(), true);
            long count = loginAttemptRepository.countFailedAttemptsByEmail(user.getEmail(), OffsetDateTime.now().minusMinutes(5));
            assertThat(count).isZero();
        }

        @Test
        void shouldReturnZeroForBlankEmail() {
            long count = loginAttemptRepository.countFailedAttemptsByEmail(" ", OffsetDateTime.now().minusMinutes(5));
            assertThat(count).isZero();
        }

        @Test
        void shouldReturnZeroForNullEmail() {
            long count = loginAttemptRepository.countFailedAttemptsByEmail(null, OffsetDateTime.now().minusMinutes(5));
            assertThat(count).isZero();
        }
    }

    private LoginAttemptEntity insertAttempt(UUID userId, String email, boolean success) {
        return insertAttempt(userId, email, success, "192.168.1.1");
    }

    private LoginAttemptEntity insertAttempt(UUID userId, String email, boolean success, String ipAddress) {
        LoginAttemptEntity attempt = createSampleLoginAttempt(userId, email, success);
        attempt.setIpAddress(ipAddress);
        return loginAttemptRepository.insert(attempt);
    }
}
