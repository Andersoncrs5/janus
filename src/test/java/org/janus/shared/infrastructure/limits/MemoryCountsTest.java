package org.janus.shared.infrastructure.limits;

import org.janus.shared.domain.throttle.RateLimit;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("MemoryCounts")
class MemoryCountsTest {

    private static final RateLimit TEN_A_MINUTE = new RateLimit(10, Duration.ofMinutes(1));

    private final TestClock clock = new TestClock();
    private final MemoryCounts counter = new MemoryCounts(clock);

    private RequestUsage last(int times) {
        return IntStream.range(0, times).mapToObj(_ -> counter.count("test", "ana", TEN_A_MINUTE)).toList().getLast();
    }

    @Test
    @DisplayName("lets as many through at once as there may be in the whole window, and tells how many are left")
    void burst() {
        assertThat(IntStream.range(0, 10).mapToObj(_ -> counter.count("test", "ana", TEN_A_MINUTE)))
                .allMatch(RequestUsage::isAllowed)
                .extracting(RequestUsage::remaining)
                .containsExactly(9, 8, 7, 6, 5, 4, 3, 2, 1, 0);

        assertThat(counter.count("test", "ana", TEN_A_MINUTE))
                .returns(false, RequestUsage::isAllowed)
                .returns(0, RequestUsage::remaining)
                .returns(Duration.ofSeconds(6), RequestUsage::retryIn)
                .returns(Duration.ofMinutes(1), RequestUsage::untilFull);
    }

    @Test
    @DisplayName("gives the requests back little by little, and not all at the end of the window")
    void refill() {
        last(10);

        clock.advance(Duration.ofSeconds(5));
        assertThat(last(1))
                .returns(false, RequestUsage::isAllowed)
                .returns(Duration.ofSeconds(1), RequestUsage::retryIn);

        clock.advance(Duration.ofSeconds(1));
        assertThat(last(1)).returns(true, RequestUsage::isAllowed).returns(0, RequestUsage::remaining);
        assertThat(last(1)).returns(false, RequestUsage::isAllowed);

        clock.advance(Duration.ofSeconds(30));
        assertThat(last(1)).returns(true, RequestUsage::isAllowed).returns(4, RequestUsage::remaining);
    }

    @Test
    @DisplayName("does not punish who goes on trying")
    void refusedOnesDoNotCount() {
        last(200);

        clock.advance(Duration.ofSeconds(6));

        assertThat(last(1).isAllowed()).isTrue();
    }

    @Test
    @DisplayName("never lets more through because nobody came for a long time")
    void noSavings() {
        last(10);

        clock.advance(Duration.ofHours(1));

        assertThat(last(1).remaining()).isEqualTo(9);
        assertThat(last(10).isAllowed()).isFalse();
    }

    @Test
    @DisplayName("counts each one alone")
    void others() {
        last(11);

        assertThat(counter.count("test", "bia", TEN_A_MINUTE)).returns(9, RequestUsage::remaining);
    }

    @RepeatedTest(5)
    @Tag("concurrency")
    @DisplayName("lets through exactly as many as it should when all come together")
    void together() throws InterruptedException {
        RateLimit limit = new RateLimit(100, Duration.ofMinutes(1));
        AtomicInteger allowed = new AtomicInteger();

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 500; i++) {
                executor.execute(() -> {
                    if (counter.count("test", "ana", limit).isAllowed()) {
                        allowed.incrementAndGet();
                    }
                });
            }
        }

        assertThat(allowed).hasValue(100);
    }

    @Test
    @DisplayName("forgets who has the whole limit again, so that many visitors do not fill the memory")
    void forgets() {
        IntStream.range(0, 50).forEach(i -> counter.count("test", "visitor " + i, TEN_A_MINUTE));
        assertThat(counter.size()).isEqualTo(50);

        clock.advance(Duration.ofMinutes(2));
        counter.count("test", "ana", TEN_A_MINUTE);

        assertThat(counter.size()).isEqualTo(1);
    }
}
