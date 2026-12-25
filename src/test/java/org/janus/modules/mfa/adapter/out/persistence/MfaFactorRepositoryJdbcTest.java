package org.janus.modules.mfa.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.domain.factor.MfaFactorType;
import org.janus.modules.mfa.port.out.MfaFactorRepository;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("MfaFactorRepositoryJdbc")
class MfaFactorRepositoryJdbcTest extends BaseTest {

    @Inject
    MfaFactorRepository repository;

    private MfaFactorEntity stored() {
        return repository.insert(sample(initUser().getId()));
    }

    private static MfaFactorEntity sample(UUID userId) {
        return MfaFactorEntity.builder()
                .userId(userId)
                .type(MfaFactorType.TOTP)
                .secret("encrypted")
                .friendlyName("phone")
                .enabledAt(OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS))
                .lastUsedStep(41L)
                .build();
    }

    @Test
    @DisplayName("finds the factor of a user")
    void finds() {
        MfaFactorEntity factor = stored();
        stored();

        assertThat(repository.findByUserId(factor.getUserId())).get()
                .usingRecursiveComparison()
                .withComparatorForType(OffsetDateTime.timeLineOrder(), OffsetDateTime.class)
                .isEqualTo(factor);
        assertThat(repository.findByUserId(UUID.randomUUID())).isEmpty();
        assertThat(repository.findByUserIdForUpdate(factor.getUserId())).contains(factor);
        assertThat(repository.findByUserIdForUpdate(UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("lets a user have one")
    void unique() {
        MfaFactorEntity factor = stored();

        assertThatThrownBy(() -> repository.insert(sample(factor.getUserId())))
                .isInstanceOfSatisfying(DataIntegrityViolationException.class,
                        e -> assertThat(e.getConstraint()).contains("uk_mfa_factors_active"));
    }

    @Test
    @DisplayName("useStep only goes forward, so no code is accepted twice")
    void usesStep() {
        MfaFactorEntity factor = stored();

        assertThat(repository.useStep(factor.getId(), 41)).isFalse();
        assertThat(repository.useStep(factor.getId(), 42)).isTrue();
        assertThat(repository.useStep(factor.getId(), 42)).isFalse();
        assertThat(repository.useStep(factor.getId(), 40)).isFalse();
        assertThat(repository.findByUserId(factor.getUserId()).orElseThrow().getLastUsedStep()).isEqualTo(42);
    }

    @Test
    @DisplayName("useStep accepts any step the first time")
    void usesFirstStep() {
        MfaFactorEntity factor = sample(initUser().getId());
        factor.setLastUsedStep(null);
        repository.insert(factor);

        assertThat(repository.useStep(factor.getId(), 1)).isTrue();
    }

    @Test
    @DisplayName("deleteByUserId leaves nothing of the secret behind")
    void deletes() {
        MfaFactorEntity factor = stored();
        MfaFactorEntity ofAnotherUser = stored();

        assertThat(repository.deleteByUserId(factor.getUserId())).isEqualTo(1);

        assertThat(repository.findByIdWithDeleted(factor.getId())).isEmpty();
        assertThat(repository.findByUserId(ofAnotherUser.getUserId())).isPresent();
    }
}
