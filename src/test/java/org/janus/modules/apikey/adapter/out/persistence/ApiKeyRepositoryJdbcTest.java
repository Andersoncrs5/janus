package org.janus.modules.apikey.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.assertj.core.api.recursive.comparison.RecursiveComparisonConfiguration;
import org.janus.modules.apikey.ApiKeySamples;
import org.janus.modules.apikey.application.dto.key.ApiKeyDTO;
import org.janus.modules.apikey.application.dto.key.ApiKeyFilterDTO;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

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
        ApiKeyEntity first = sample(user);
        first.setNetworks(Set.of("203.0.113.0/24", "2001:db8::/32"));
        repository.insert(first);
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

    static Stream<Arguments> filters() {
        return Stream.of(
                filter("the owner", key -> ApiKeyFilterDTO.builder().userId(key.getUserId())),
                filter("a part of the name", key -> ApiKeyFilterDTO.builder().name("THE one")),
                filter("how it starts", key -> ApiKeyFilterDTO.builder().start(key.getStart())),
                filter("what it may do", key -> ApiKeyFilterDTO.builder().permission("sessions:revoke")),
                filter("not expired", key -> ApiKeyFilterDTO.builder().includeExpired(false)),
                filter("when it expires", key -> ApiKeyFilterDTO.builder()
                        .expiresAtFrom(key.getExpiresAt()).expiresAtTo(key.getExpiresAt())),
                filter("not used since", key -> ApiKeyFilterDTO.builder().notUsedSince(OffsetDateTime.now().minusDays(9))));
    }

    private static Arguments filter(String name, Function<ApiKeyEntity, ApiKeyFilterDTO.ApiKeyFilterDTOBuilder<?, ?>> filter) {
        return argumentSet(name, filter);
    }

    @ParameterizedTest
    @MethodSource("filters")
    @DisplayName("narrows the listing by")
    void filters(Function<ApiKeyEntity, ApiKeyFilterDTO.ApiKeyFilterDTOBuilder<?, ?>> filter) {
        ApiKeyEntity wanted = ApiKeySamples.keyOf(initUser().getId(), ApiKeySecret.generate(), "sessions:revoke");
        wanted.setName("The one that we want");
        ApiKeyEntity other = sample(initUser().getId());
        other.setCreatedAt(OffsetDateTime.now().minusDays(2));
        other.setExpiresAt(OffsetDateTime.now().minusDays(1));
        other.setLastUsedAt(OffsetDateTime.now().minusDays(1));

        List<UUID> found = List.of(repository.insert(wanted).getId(), repository.insert(other).getId());

        assertThat(repository.findAll(filter.apply(wanted).size(100).build()).getContent())
                .extracting(ApiKeyEntity::getId)
                .contains(found.getFirst())
                .doesNotContain(found.getLast());
    }

    @Test
    @DisplayName("shows the revoked keys only to who asks for them")
    void revoked() {
        ApiKeyEntity key = repository.insert(sample(initUser().getId()));
        repository.deleteById(key.getId());

        assertThat(repository.findAll(ApiKeyFilterDTO.builder().userId(key.getUserId()).build()).getContent()).isEmpty();
        assertThat(repository.findAll(ApiKeyFilterDTO.builder().userId(key.getUserId()).seeDeleted(true).build())
                .getContent()).singleElement().extracting(ApiKeyDTO::of)
                .satisfies(revoked -> assertThat(revoked.revokedAt()).isNotNull());
    }
}
