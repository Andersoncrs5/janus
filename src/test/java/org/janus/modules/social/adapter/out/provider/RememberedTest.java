package org.janus.modules.social.adapter.out.provider;

import org.janus.modules.social.domain.profile.ProviderException;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.janus.modules.social.domain.profile.ProviderException.Kind.UNAVAILABLE;

@Tag("unit")
@DisplayName("Remembered")
class RememberedTest {

    private final TestClock clock = new TestClock();
    private final AtomicInteger questions = new AtomicInteger();
    private final Remembered<Integer> value =
            new Remembered<>(questions::incrementAndGet, Duration.ofHours(1), clock);

    @Test
    @DisplayName("is asked for again when it is old")
    void old() {
        assertThat(value.get()).isEqualTo(1);
        clock.advance(Duration.ofMinutes(59));
        assertThat(value.get()).isEqualTo(1);
        clock.advance(Duration.ofMinutes(1));
        assertThat(value.get()).isEqualTo(2);
    }

    @Test
    @DisplayName("is asked for again when somebody misses something in it, once a minute")
    void again() {
        assertThat(value.newer()).isEqualTo(1);
        assertThat(value.newer()).isEqualTo(1);
        clock.advance(Duration.ofMinutes(1));
        assertThat(value.newer()).isEqualTo(2);
    }

    @RepeatedTest(5)
    @Tag("concurrency")
    @DisplayName("is asked for by one, however many need it")
    void together() throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> seen = new CopyOnWriteArrayList<>();
        try (ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 50; i++) {
                threads.submit(() -> {
                    start.await();
                    return seen.add(value.get());
                });
            }
            start.countDown();
        }
        assertThat(seen).hasSize(50).containsOnly(1);
    }

    @Test
    @DisplayName("tells the problem while nobody ever knew it")
    void problem() {
        ProviderException problem = new ProviderException(UNAVAILABLE, "nobody there", null);
        Remembered<String> unknown = new Remembered<>(() -> {
            throw problem;
        }, Duration.ofHours(1), clock);

        assertThatThrownBy(unknown::get).isSameAs(problem);
    }
}
