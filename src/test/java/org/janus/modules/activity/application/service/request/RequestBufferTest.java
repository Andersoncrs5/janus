package org.janus.modules.activity.application.service.request;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.janus.modules.activity.RequestSamples;
import org.janus.modules.activity.domain.request.RequestRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("RequestBuffer")
class RequestBufferTest {

    private final MeterRegistry meters = new SimpleMeterRegistry();
    private final RequestBuffer buffer = new RequestBuffer(meters);

    private void add(int howMany) {
        IntStream.range(0, howMany).forEach(i -> buffer.add(RequestSamples.request().millis(i).build()));
    }

    private double lost() {
        return meters.get("janus.request.records.lost").counter().count();
    }

    @Test
    @DisplayName("gives the requests in their order, some at a time")
    void order() {
        add(RequestBuffer.BATCH + 2);

        assertThat(buffer.take()).hasSize(RequestBuffer.BATCH).first().returns(0, RequestRecord::millis);
        assertThat(buffer.take()).extracting(RequestRecord::millis)
                .containsExactly(RequestBuffer.BATCH, RequestBuffer.BATCH + 1);
        assertThat(buffer.take()).isEmpty();
        assertThat(lost()).isZero();
    }

    @Test
    @DisplayName("forgets requests, and counts them, before it takes all the memory")
    void full() {
        add(RequestBuffer.CAPACITY + 3);

        assertThat(lost()).isEqualTo(3);
        assertThat(buffer.take()).first().returns(0, RequestRecord::millis);
    }
}
