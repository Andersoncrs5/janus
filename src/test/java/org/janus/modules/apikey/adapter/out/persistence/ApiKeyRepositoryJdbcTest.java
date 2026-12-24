package org.janus.modules.apikey.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.assertj.core.api.recursive.comparison.RecursiveComparisonConfiguration;
import org.janus.modules.apikey.ApiKeySamples;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@DisplayName("ApiKeyRepositoryJdbc")
class ApiKeyRepositoryJdbcTest extends BaseTest {

    @Inject
    ApiKeyRepository repository;

    private static ApiKeyEntity sample(UUID userId) {
        return ApiKeySamples.keyOf(userId, ApiKeySecret.generate(), "users:read", "users:create");
    }

    @Test
    @DisplayName("finds the keys of a user, the newest first, also the ones that expired, but not the revoked ones")
    void finds() {
        UUID user = initUser().getId();
        ApiKeyEntity first = repository.insert(sample(user));
        ApiKeyEntity second = sample(user);
        second.setCreatedAt(OffsetDateTime.now().plusDays(1).truncatedTo(ChronoUnit.MICROS));
        second.setExpiresAt(second.getCreatedAt().plusDays(1));
        repository.insert(second);
        repository.deleteById(repository.insert(sample(user)).getId());
        repository.insert(sample(initUser().getId()));

        assertThat(repository.findByUserId(user))
                .usingRecursiveFieldByFieldElementComparator(RecursiveComparisonConfiguration.builder()
                        .withComparatorForType(OffsetDateTime.timeLineOrder(), OffsetDateTime.class).build())
                .containsExactly(second, first);
    }

    @Test
    @DisplayName("counts only the keys that work")
    void counts() {
        UUID user = initUser().getId();
        ApiKeyEntity key = repository.insert(sample(user));
        repository.deleteById(repository.insert(sample(user)).getId());

        assertThat(repository.countActive(user, OffsetDateTime.now())).isEqualTo(1);
        assertThat(repository.countActive(user, key.getExpiresAt())).isZero();
    }

    @Test
    @DisplayName("finds a key by its hash while it works")
    void findsActive() {
        UUID user = initUser().getId();
        ApiKeyEntity key = repository.insert(sample(user));
        ApiKeyEntity revoked = repository.insert(sample(user));
        repository.deleteById(revoked.getId());
        OffsetDateTime now = OffsetDateTime.now();

        assertThat(repository.findActive(key.getHash(), now)).get().returns(key.getId(), ApiKeyEntity::getId);
        assertThat(repository.findActive(key.getHash(), key.getExpiresAt())).isEmpty();
        assertThat(repository.findActive(revoked.getHash(), now)).isEmpty();
        assertThat(repository.findActive("unknown", now)).isEmpty();
    }

    @Test
    @DisplayName("records when a key was used, and from where")
    void recordsUse() {
        ApiKeyEntity key = repository.insert(sample(initUser().getId()));
        OffsetDateTime now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);

        repository.recordUse(key.getId(), now, "2001:db8::9");

        ApiKeyEntity used = repository.findById(key.getId()).orElseThrow();
        assertThat(used.getLastUsedAt()).isEqualTo(now);
        assertThat(used.getLastUsedFrom()).isEqualTo("2001:db8::9");
    }
}
