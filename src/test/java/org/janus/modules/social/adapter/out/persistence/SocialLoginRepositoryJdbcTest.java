package org.janus.modules.social.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.modules.social.port.out.SocialLoginRepository;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("SocialLoginRepositoryJdbc")
class SocialLoginRepositoryJdbcTest extends BaseTest {

    @Inject
    SocialLoginRepository repository;

    private SocialLoginEntity stored(UUID userId, String provider, String subject) {
        return repository.insert(SocialLoginEntity.builder()
                .userId(userId).provider(provider).subject(subject).label("ana@example.org").build());
    }

    @Test
    @DisplayName("finds the ones of a user, the oldest first")
    void finds() {
        UUID user = initUser().getId();
        SocialLoginEntity second = repository.insert(SocialLoginEntity.builder()
                .userId(user).provider("github").subject("2").label("ana")
                .createdAt(OffsetDateTime.now().plusDays(1)).build());
        SocialLoginEntity first = stored(user, "google", "1");
        stored(initUser().getId(), "google", "3");

        assertThat(repository.findByUserId(user)).containsExactly(first, second);
        assertThat(repository.findByUserId(user).getFirst())
                .returns("google", SocialLoginEntity::getProvider)
                .returns("1", SocialLoginEntity::getSubject)
                .returns("ana@example.org", SocialLoginEntity::getLabel)
                .returns(null, SocialLoginEntity::getLastUsedAt);
    }

    @Test
    @DisplayName("finds whose account somebody is at a provider, which another provider may call the same")
    void findsByIdentity() {
        SocialLoginEntity google = stored(initUser().getId(), "google", "7");
        SocialLoginEntity github = stored(initUser().getId(), "github", "7");

        assertThat(repository.findByIdentityForUpdate("google", "7")).contains(google);
        assertThat(repository.findByIdentityForUpdate("github", "7")).contains(github);
        assertThat(repository.findByIdentityForUpdate("google", "8")).isEmpty();
    }

    @Test
    @DisplayName("lets nobody at a provider be two users")
    void unique() {
        stored(initUser().getId(), "google", "7");

        assertThatThrownBy(() -> stored(initUser().getId(), "google", "7"))
                .isInstanceOfSatisfying(DataIntegrityViolationException.class,
                        e -> assertThat(e.getConstraint()).contains("uk_social_logins_identity"));
    }

    @Test
    @DisplayName("forgets the ones of a user")
    void forgets() {
        UUID user = initUser().getId();
        stored(user, "google", "1");
        stored(user, "github", "2");
        SocialLoginEntity another = stored(initUser().getId(), "google", "3");

        repository.deleteByUserId(user);

        assertThat(repository.findByUserId(user)).isEmpty();
        assertThat(repository.findByIdentityForUpdate("google", "3")).contains(another);
    }
}
