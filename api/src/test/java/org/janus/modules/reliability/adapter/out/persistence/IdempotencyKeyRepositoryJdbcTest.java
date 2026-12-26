package org.janus.modules.reliability.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.reliability.domain.idempotency.IdempotencyRecord;
import org.janus.modules.reliability.domain.idempotency.IdempotentRequest;
import org.janus.modules.reliability.port.out.IdempotencyKeyRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("IdempotencyKeyRepositoryJdbc")
class IdempotencyKeyRepositoryJdbcTest {

    @Inject
    IdempotencyKeyRepository repository;

    private final IdempotentRequest request = new IdempotentRequest("user", UUID.randomUUID(), "fingerprint");

    private static OffsetDateTime in(Duration duration) {
        return OffsetDateTime.now().plus(duration);
    }

    @Test
    @DisplayName("reserves a key for one request")
    void reservesOnce() {
        UUID reservation = repository.reserve(request, in(Duration.ofMinutes(1))).orElseThrow();

        assertThat(repository.reserve(request, in(Duration.ofMinutes(1)))).isEmpty();
        assertThat(repository.find(request)).contains(new IdempotencyRecord("fingerprint", null));

        repository.complete(reservation, "answer", in(Duration.ofDays(1)));
        assertThat(repository.find(request)).contains(new IdempotencyRecord("fingerprint", "answer"));
        assertThat(repository.reserve(request, in(Duration.ofMinutes(1)))).isEmpty();
    }

    @Test
    @DisplayName("separates the keys of different callers")
    void perCaller() {
        repository.reserve(request, in(Duration.ofMinutes(1)));
        IdempotentRequest other = new IdempotentRequest("another user", request.key(), "fingerprint");

        assertThat(repository.find(other)).isEmpty();
        assertThat(repository.reserve(other, in(Duration.ofMinutes(1)))).isPresent();
    }

    @Test
    @DisplayName("gives an expired key to the next request, and ignores what the first one still does")
    void expiredKey() {
        UUID abandoned = repository.reserve(request, in(Duration.ofSeconds(-1))).orElseThrow();
        IdempotentRequest next = new IdempotentRequest("user", request.key(), "another fingerprint");

        assertThat(repository.find(request)).isEmpty();
        UUID reservation = repository.reserve(next, in(Duration.ofMinutes(1))).orElseThrow();

        repository.complete(abandoned, "late answer", in(Duration.ofDays(1)));
        repository.delete(abandoned);
        assertThat(repository.find(request)).contains(new IdempotencyRecord("another fingerprint", null));
        repository.delete(reservation);
        assertThat(repository.find(request)).isEmpty();
    }

    @RepeatedTest(5)
    @Tag("concurrency")
    @DisplayName("gives the key to only one of many requests that arrive together")
    void concurrentRequests() throws InterruptedException {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Optional<UUID>>> reservations = executor.invokeAll(
                    Collections.nCopies(16, () -> repository.reserve(request, in(Duration.ofMinutes(1)))));

            assertThat(reservations).extracting(Future::resultNow).filteredOn(Optional::isPresent).hasSize(1);
        }
    }
}
