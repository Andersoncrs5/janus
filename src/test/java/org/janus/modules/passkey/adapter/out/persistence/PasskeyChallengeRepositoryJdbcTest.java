package org.janus.modules.passkey.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.passkey.domain.ceremony.Ceremony;
import org.janus.modules.passkey.port.out.PasskeyChallengeRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("PasskeyChallengeRepositoryJdbc")
class PasskeyChallengeRepositoryJdbcTest extends BaseTest {

    @Inject
    PasskeyChallengeRepository repository;

    @Test
    @DisplayName("deletes a challenge once, before it expires")
    void deletesOnce() {
        UUID user = initUser().getId();
        OffsetDateTime end = OffsetDateTime.now().plusMinutes(5).truncatedTo(ChronoUnit.MICROS);
        repository.insert(Ceremony.REGISTRATION, user, "hash", end);

        assertThat(repository.delete(Ceremony.REGISTRATION, user, "hash", end)).isFalse();
        assertThat(repository.delete(Ceremony.REGISTRATION, user, "hash", end.minusSeconds(1))).isTrue();
        assertThat(repository.delete(Ceremony.REGISTRATION, user, "hash", end.minusSeconds(1))).isFalse();
    }

    @Test
    @DisplayName("deletes it only for who and for what it was made")
    void bound() {
        UUID user = initUser().getId();
        OffsetDateTime now = OffsetDateTime.now();
        repository.insert(Ceremony.REGISTRATION, user, "of a user", now.plusMinutes(5));
        repository.insert(Ceremony.AUTHENTICATION, null, "of anybody", now.plusMinutes(5));

        assertThat(repository.delete(Ceremony.AUTHENTICATION, user, "of a user", now)).isFalse();
        assertThat(repository.delete(Ceremony.REGISTRATION, initUser().getId(), "of a user", now)).isFalse();
        assertThat(repository.delete(Ceremony.REGISTRATION, null, "of a user", now)).isFalse();
        assertThat(repository.delete(Ceremony.AUTHENTICATION, user, "of anybody", now)).isFalse();
        assertThat(repository.delete(Ceremony.REGISTRATION, user, "of a user", now)).isTrue();
        assertThat(repository.delete(Ceremony.AUTHENTICATION, null, "of anybody", now)).isTrue();
    }
}
