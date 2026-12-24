package org.janus.modules.authentication.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authentication.port.out.LoginChallengeRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@DisplayName("LoginChallengeRepositoryJdbc")
class LoginChallengeRepositoryJdbcTest extends BaseTest {

    @Inject
    LoginChallengeRepository repository;

    @Test
    @DisplayName("finds the user of a login until it expires")
    void finds() {
        UUID user = initUser().getId();
        OffsetDateTime end = OffsetDateTime.now().plusMinutes(5).truncatedTo(ChronoUnit.MICROS);
        repository.insert(user, "hash", end);

        assertThat(repository.findUserId("hash", end.minusSeconds(1))).contains(user);
        assertThat(repository.findUserId("hash", end)).isEmpty();
        assertThat(repository.findUserId("another", end.minusSeconds(1))).isEmpty();
    }

    @Test
    @DisplayName("deletes one login, or all of a user")
    void deletes() {
        UUID user = initUser().getId();
        UUID another = initUser().getId();
        OffsetDateTime now = OffsetDateTime.now();
        for (String hash : List.of("a", "b", "c")) {
            repository.insert(user, hash, now.plusMinutes(5));
        }
        repository.insert(another, "d", now.plusMinutes(5));

        assertThat(repository.delete("a")).isTrue();
        assertThat(repository.delete("a")).isFalse();
        repository.deleteByUserId(user);

        assertThat(repository.findUserId("b", now)).isEmpty();
        assertThat(repository.findUserId("c", now)).isEmpty();
        assertThat(repository.findUserId("d", now)).contains(another);
    }
}
