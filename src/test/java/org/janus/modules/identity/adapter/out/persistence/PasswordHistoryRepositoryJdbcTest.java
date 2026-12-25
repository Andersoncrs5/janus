package org.janus.modules.identity.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.identity.port.out.PasswordHistoryRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("PasswordHistoryRepositoryJdbc")
class PasswordHistoryRepositoryJdbcTest extends BaseTest {

    @Inject
    PasswordHistoryRepository repository;

    @Test
    @DisplayName("finds the last passwords of a user, the newest first")
    void findsLast() {
        UUID userId = initUser().getId();
        List.of("first", "second", "third").forEach(hash -> repository.insert(userId, hash));
        repository.insert(initUser().getId(), "of somebody else");

        assertThat(repository.findLast(userId, 2)).containsExactly("third", "second");
        assertThat(repository.findLast(userId, 10)).containsExactly("third", "second", "first");
        assertThat(repository.findLast(userId, 0)).isEmpty();
    }

    @Test
    @DisplayName("deletes the oldest passwords of a user")
    void deletesOldest() {
        UUID userId = initUser().getId();
        UUID otherId = initUser().getId();
        List.of("first", "second", "third").forEach(hash -> repository.insert(userId, hash));
        repository.insert(otherId, "of somebody else");

        repository.deleteAllButLast(userId, 1);

        assertThat(repository.findLast(userId, 10)).containsExactly("third");
        assertThat(repository.findLast(otherId, 10)).containsExactly("of somebody else");
    }
}
