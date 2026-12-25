package org.janus.modules.identity.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@Tag("integration")
@DisplayName("UserCredentialsRepositoryJdbc")
class UserCredentialsRepositoryJdbcTest extends BaseTest {

    private String storedHash(UserCredentialsEntity credentials) {
        return userCredentialRepository.findByUserId(credentials.getUserId()).orElseThrow().getPasswordHash();
    }

    @Test
    @DisplayName("stores the hash of the password of a user")
    void inserts() {
        UserCredentialsEntity credentials = createSampleCredentials(initUser().getId());

        UserCredentialsEntity saved = userCredentialRepository.insert(credentials);

        assertThat(saved.getId()).isEqualTo(credentials.getId());
        assertThat(storedHash(credentials)).isEqualTo(credentials.getPasswordHash());
        assertThat(userCredentialRepository.findByUserId(UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("replaces the hash, unless somebody else did it first")
    void updates() {
        UserCredentialsEntity credentials = initCredentials();
        credentials.setPasswordHash("$argon2id$another");

        userCredentialRepository.save(credentials);
        assertThat(storedHash(credentials)).isEqualTo("$argon2id$another");

        credentials.setVersion(99L);
        assertThatThrownBy(() -> userCredentialRepository.save(credentials))
                .isInstanceOf(OptimisticLockException.class);
    }

    @Test
    @DisplayName("replaces the hash of the same password, unless the password changed")
    void replacesHash() {
        UserCredentialsEntity credentials = initCredentials();
        String hash = credentials.getPasswordHash();

        userCredentialRepository.replaceHash(credentials.getUserId(), "another hash", "wrong");
        userCredentialRepository.replaceHash(UUID.randomUUID(), hash, "wrong");
        assertThat(storedHash(credentials)).isEqualTo(hash);

        userCredentialRepository.replaceHash(credentials.getUserId(), hash, "new hash");
        assertThat(storedHash(credentials)).isEqualTo("new hash");
    }

    @Test
    @DisplayName("keeps one password for each user")
    void onlyOne() {
        UserCredentialsEntity another = createSampleCredentials(initCredentials().getUserId());

        assertThatThrownBy(() -> userCredentialRepository.insert(another))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_user_credentials_active");
    }

    @Test
    @DisplayName("does not find a deleted password")
    void deletes() {
        UserCredentialsEntity credentials = initCredentials();

        assertThat(userCredentialRepository.deleteById(credentials.getId())).isEqualTo(1);
        assertThat(userCredentialRepository.deleteById(credentials.getId())).isZero();
        assertThat(userCredentialRepository.findByUserId(credentials.getUserId())).isEmpty();
    }
}
