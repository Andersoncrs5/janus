package org.janus.modules.mfa.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.mfa.port.out.RecoveryCodeRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("RecoveryCodeRepositoryJdbc")
class RecoveryCodeRepositoryJdbcTest extends BaseTest {

    @Inject
    RecoveryCodeRepository repository;

    @Test
    @DisplayName("lets each code be used once, and only by its user")
    void uses() {
        UUID user = initUser().getId();
        UUID another = initUser().getId();
        OffsetDateTime now = OffsetDateTime.now();
        repository.insertAll(user, List.of("a", "b", "c"));
        repository.insertAll(another, List.of("d"));

        assertThat(repository.use(user, "d", now)).isFalse();
        assertThat(repository.use(user, "a", now)).isTrue();
        assertThat(repository.use(user, "a", now)).isFalse();

        assertThat(repository.countUnused(user)).isEqualTo(2);
        assertThat(repository.countUnused(another)).isEqualTo(1);
    }

    @Test
    @DisplayName("deletes the codes of one user")
    void deletes() {
        UUID user = initUser().getId();
        UUID another = initUser().getId();
        repository.insertAll(user, List.of("a", "b"));
        repository.insertAll(another, List.of("c"));

        repository.deleteByUserId(user);

        assertThat(repository.countUnused(user)).isZero();
        assertThat(repository.countUnused(another)).isEqualTo(1);
    }
}
