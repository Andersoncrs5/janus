package org.janus.modules.keys.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.modules.keys.port.out.SigningKeyRepository;
import org.janus.shared.domain.security.SecretTokens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("SigningKeyRepositoryJdbc")
class SigningKeyRepositoryJdbcTest {

    @Inject
    SigningKeyRepository repository;

    private SigningKeyEntity insert(Consumer<SigningKeyEntity> change) {
        SigningKeyEntity key = SigningKeyEntity.builder()
                .kid(SecretTokens.generate())
                .algorithm("RS256")
                .publicKey("public")
                .privateKey("private")
                .activeFrom(OffsetDateTime.now().minusDays(1).truncatedTo(ChronoUnit.MICROS))
                .build();
        change.accept(key);
        return repository.insert(key);
    }

    @Test
    @TestTransaction
    @DisplayName("stores every field")
    void roundTrip() {
        OffsetDateTime later = OffsetDateTime.now().plusDays(1).truncatedTo(ChronoUnit.MICROS);
        SigningKeyEntity key = insert(it -> {
            it.setExpiresAt(later);
            it.setRevokedAt(later);
        });

        assertThat(repository.findByKid(key.getKid())).get()
                .usingRecursiveComparison()
                .withComparatorForType(OffsetDateTime.timeLineOrder(), OffsetDateTime.class)
                .isEqualTo(key);
        assertThat(key.getExpiresAt()).isEqualTo(later);
        assertThat(key.getRevokedAt()).isEqualTo(later);
        assertThat(repository.findByKid("unknown")).isEmpty();
        assertThat(repository.findByKidForUpdate(key.getKid())).contains(key);
        assertThat(repository.findByKidForUpdate("unknown")).isEmpty();
    }

    @Test
    @TestTransaction
    @DisplayName("publishes the keys in the order that they sign, without the expired and the revoked ones")
    void findsPublished() {
        SigningKeyEntity next = insert(key -> key.setActiveFrom(OffsetDateTime.now().plusDays(1)));
        SigningKeyEntity retired = insert(key -> key.setExpiresAt(OffsetDateTime.now().plusDays(1)));
        SigningKeyEntity expired = insert(key -> key.setExpiresAt(OffsetDateTime.now().minusHours(1)));
        SigningKeyEntity revoked = insert(key -> key.setRevokedAt(OffsetDateTime.now()));

        assertThat(repository.findPublished())
                .contains(retired, next)
                .doesNotContain(expired, revoked)
                .isSortedAccordingTo(Comparator.comparing(SigningKeyEntity::getActiveFrom));
    }

    @Test
    @TestTransaction
    @DisplayName("sets the end of the replaced keys, except the ones that already have it")
    void expiresOthers() {
        SigningKeyEntity replaced = insert(key -> { });
        SigningKeyEntity ending = insert(key -> key.setExpiresAt(OffsetDateTime.now().plusHours(1)));
        SigningKeyEntity current = insert(key -> { });
        OffsetDateTime end = OffsetDateTime.now().plusDays(2).truncatedTo(ChronoUnit.MICROS);

        repository.expireOthers(current.getKid(), end);

        assertThat(repository.findByKid(replaced.getKid()).orElseThrow().getExpiresAt()).isEqualTo(end);
        assertThat(repository.findByKid(ending.getKid()).orElseThrow().getExpiresAt()).isBefore(end);
        assertThat(repository.findByKid(current.getKid()).orElseThrow().getExpiresAt()).isNull();
    }
}
