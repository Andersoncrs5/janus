package org.janus.modules.oauth.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.assertj.core.api.recursive.comparison.RecursiveComparisonConfiguration;
import org.janus.modules.oauth.domain.client.ClientSecret;
import org.janus.modules.oauth.domain.entity.ClientSecretEntity;
import org.janus.modules.oauth.port.out.ClientSecretRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.oauth.OAuthClientSamples.service;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("ClientSecretRepositoryJdbc")
class ClientSecretRepositoryJdbcTest extends BaseTest {

    private static final OffsetDateTime NOW = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);

    @Inject
    ClientSecretRepository repository;
    @Inject
    OAuthClientRepository clients;

    private static ClientSecretEntity secretOf(UUID client, OffsetDateTime expiresAt) {
        ClientSecret secret = ClientSecret.generate();
        return ClientSecretEntity.builder()
                .client(client)
                .start(secret.start())
                .hash(secret.hash())
                .createdAt(NOW.minusDays(1))
                .expiresAt(expiresAt)
                .build();
    }

    @Test
    @DisplayName("finds the secrets of an application, the newest first, and counts the ones that work")
    void finds() {
        UUID client = clients.insert(service().build()).getId();
        ClientSecretEntity forever = repository.insert(secretOf(client, null));
        ClientSecretEntity expired = secretOf(client, NOW.minusHours(1));
        expired.setCreatedAt(NOW.minusDays(2));
        repository.insert(expired);
        ClientSecretEntity gone = repository.insert(secretOf(client, null));
        repository.deleteById(gone.getId());
        repository.insert(secretOf(clients.insert(service().build()).getId(), null));

        assertThat(repository.findByClient(client))
                .usingRecursiveFieldByFieldElementComparator(RecursiveComparisonConfiguration.builder()
                        .withComparatorForType(OffsetDateTime.timeLineOrder(), OffsetDateTime.class).build())
                .containsExactly(forever, expired);
        assertThat(repository.countActive(client, NOW)).isEqualTo(1);
        assertThat(repository.countActive(client, NOW.minusHours(2))).isEqualTo(2);
    }

    @Test
    @DisplayName("finds a secret that works by its hash, and remembers when it was used")
    void active() {
        UUID client = clients.insert(service().build()).getId();
        ClientSecretEntity secret = repository.insert(secretOf(client, NOW.plusHours(1)));

        assertThat(repository.findActive(secret.getHash(), NOW)).get()
                .returns(secret.getId(), ClientSecretEntity::getId)
                .returns(null, ClientSecretEntity::getLastUsedAt);
        assertThat(repository.findActive(secret.getHash(), NOW.plusHours(1))).isEmpty();

        repository.recordUse(secret.getId(), NOW);
        assertThat(repository.findActive(secret.getHash(), NOW)).get()
                .extracting(ClientSecretEntity::getLastUsedAt, InstanceOfAssertFactories.OFFSET_DATE_TIME)
                .isEqualTo(NOW);

        repository.deleteById(secret.getId());
        assertThat(repository.findActive(secret.getHash(), NOW)).isEmpty();
    }

    @Test
    @DisplayName("tells whether a secret still works")
    void works() {
        UUID client = clients.insert(service().build()).getId();
        UUID secret = repository.insert(secretOf(client, NOW.plusHours(1))).getId();

        assertThat(repository.isActive(secret, NOW)).isTrue();
        assertThat(repository.isActive(secret, NOW.plusHours(1))).isFalse();

        repository.deleteById(secret);
        assertThat(repository.isActive(secret, NOW)).isFalse();
    }
}
