package org.janus.modules.passkey.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.assertj.core.api.recursive.comparison.RecursiveComparisonConfiguration;
import org.janus.modules.passkey.domain.ceremony.PasskeyUse;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.modules.passkey.port.out.PasskeyRepository;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("PasskeyRepositoryJdbc")
class PasskeyRepositoryJdbcTest extends BaseTest {

    @Inject
    PasskeyRepository repository;

    private PasskeyEntity stored(UUID userId) {
        return repository.insert(sample(userId, UUID.randomUUID().toString()));
    }

    private static PasskeyEntity sample(UUID userId, String credentialId) {
        return PasskeyEntity.builder()
                .userId(userId)
                .credentialId(credentialId)
                .publicKey(new byte[]{1, 2, 3})
                .signCount(4)
                .aaguid(UUID.randomUUID())
                .transports(Set.of("internal", "hybrid"))
                .backupEligible(true)
                .backedUp(false)
                .name("phone")
                .lastUsedAt(OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS))
                .build();
    }

    @Test
    @DisplayName("finds the passkeys of a user, the oldest first")
    void finds() {
        UUID user = initUser().getId();
        PasskeyEntity second = sample(user, "second");
        second.setCreatedAt(OffsetDateTime.now().plusDays(1).truncatedTo(ChronoUnit.MICROS));
        repository.insert(second);
        PasskeyEntity first = stored(user);
        stored(initUser().getId());

        assertThat(repository.findByUserId(user))
                .usingRecursiveFieldByFieldElementComparator(RecursiveComparisonConfiguration.builder()
                        .withComparatorForType(OffsetDateTime.timeLineOrder(), OffsetDateTime.class).build())
                .containsExactly(first, second);
        assertThat(repository.findByUserId(UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("deletes the passkeys of a user, and of nobody else")
    void deletesByUser() {
        UUID user = initUser().getId();
        stored(user);
        stored(user);
        UUID another = initUser().getId();
        stored(another);

        repository.deleteByUserId(user);

        assertThat(repository.findByUserId(user)).isEmpty();
        assertThat(repository.findByUserId(another)).hasSize(1);
    }

    @Test
    @DisplayName("finds a passkey by how the authenticator calls it")
    void findsByCredential() {
        PasskeyEntity passkey = stored(initUser().getId());

        assertThat(repository.findByCredentialId(passkey.getCredentialId())).contains(passkey);
        assertThat(repository.findByCredentialId("unknown")).isEmpty();
    }

    @Test
    @DisplayName("records the use of a passkey, unless it was removed")
    void recordsUse() {
        UUID id = stored(initUser().getId()).getId();
        OffsetDateTime at = OffsetDateTime.now().plusHours(1).truncatedTo(ChronoUnit.MICROS);

        assertThat(repository.recordUse(id, new PasskeyUse(9, true), at)).isTrue();

        assertThat(repository.findById(id)).hasValueSatisfying(passkey -> assertThat(passkey)
                .returns(9L, PasskeyEntity::getSignCount)
                .returns(true, PasskeyEntity::isBackedUp)
                .returns(at.toInstant(), used -> used.getLastUsedAt().toInstant()));
        assertThat(repository.recordUse(UUID.randomUUID(), new PasskeyUse(9, true), at)).isFalse();
    }

    @Test
    @DisplayName("stores each passkey once, whoever it is of")
    void unique() {
        PasskeyEntity passkey = stored(initUser().getId());

        assertThatThrownBy(() -> repository.insert(sample(initUser().getId(), passkey.getCredentialId())))
                .isInstanceOfSatisfying(DataIntegrityViolationException.class,
                        e -> assertThat(e.getConstraint()).contains("uk_passkeys_credential_id"));
    }
}
