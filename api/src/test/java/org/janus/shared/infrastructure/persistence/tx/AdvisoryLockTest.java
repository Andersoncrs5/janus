package org.janus.shared.infrastructure.persistence.tx;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.transaction.TransactionalException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.locks.LockSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@Tag("integration")
@DisplayName("AdvisoryLock")
class AdvisoryLockTest {

    @Inject
    AdvisoryLock lock;

    @Test
    @DisplayName("makes a transaction wait until the one that has the lock ends")
    void waitsForTheOther() throws Exception {
        List<String> events = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch locked = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<?> first = executor.submit(() -> QuarkusTransaction.requiringNew().run(() -> {
                lock.acquire("AdvisoryLockTest");
                locked.countDown();
                LockSupport.parkNanos(Duration.ofMillis(200).toNanos());
                events.add("first");
            }));
            locked.await();

            QuarkusTransaction.requiringNew().run(() -> {
                lock.acquire("AdvisoryLockTest");
                events.add("second");
            });

            first.get();
        }
        assertThat(events).containsExactly("first", "second");
    }

    @Test
    @DisplayName("lets a transaction that is in no hurry leave the work to the one that has the lock")
    void doesNotWait() {
        QuarkusTransaction.requiringNew().run(() -> {
            assertThat(lock.tryAcquire("AdvisoryLockTest")).isTrue();
            assertThat(QuarkusTransaction.requiringNew().call(() -> lock.tryAcquire("AdvisoryLockTest"))).isFalse();
        });

        assertThat(QuarkusTransaction.requiringNew().call(() -> lock.tryAcquire("AdvisoryLockTest"))).isTrue();
    }

    @Test
    @DisplayName("refuses to run without a transaction, which would release the lock at once")
    void needsTransaction() {
        assertThatThrownBy(() -> lock.acquire("AdvisoryLockTest")).isInstanceOf(TransactionalException.class);
        assertThatThrownBy(() -> lock.tryAcquire("AdvisoryLockTest")).isInstanceOf(TransactionalException.class);
    }
}
