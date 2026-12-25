package org.janus.modules.authentication.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.domain.session.WaitingLogin;
import org.janus.modules.authentication.port.out.LoginChallengeRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("LoginChallengeRepositoryJdbc")
class LoginChallengeRepositoryJdbcTest extends BaseTest {

    @Inject
    LoginChallengeRepository repository;

    private static WaitingLogin login(UserEntity user) {
        return new WaitingLogin(user.getId(), AuthenticationMethod.PASSKEY);
    }

    @Test
    @DisplayName("finds a login until it expires")
    void finds() {
        WaitingLogin login = login(initUser());
        OffsetDateTime end = OffsetDateTime.now().plusMinutes(5).truncatedTo(ChronoUnit.MICROS);
        repository.insert(login, "hash", end);

        assertThat(repository.find("hash", end.minusSeconds(1))).contains(login);
        assertThat(repository.find("hash", end)).isEmpty();
        assertThat(repository.find("another", end.minusSeconds(1))).isEmpty();
    }

    @Test
    @DisplayName("deletes one login, or all of a user")
    void deletes() {
        WaitingLogin login = login(initUser());
        WaitingLogin another = login(initUser());
        OffsetDateTime now = OffsetDateTime.now();
        for (String hash : List.of("a", "b", "c")) {
            repository.insert(login, hash, now.plusMinutes(5));
        }
        repository.insert(another, "d", now.plusMinutes(5));

        assertThat(repository.delete("a")).isTrue();
        assertThat(repository.delete("a")).isFalse();
        repository.deleteByUserId(login.userId());

        assertThat(repository.find("b", now)).isEmpty();
        assertThat(repository.find("c", now)).isEmpty();
        assertThat(repository.find("d", now)).contains(another);
    }
}
