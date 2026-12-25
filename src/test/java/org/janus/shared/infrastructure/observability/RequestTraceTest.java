package org.janus.shared.infrastructure.observability;

import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("RequestTrace")
class RequestTraceTest {

    private static final String TRACEPARENT = "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01";

    @Test
    @DisplayName("goes on with the trace that something waited with, and then with none")
    void resumes() {
        try (Scope _ = RequestTrace.resume(TRACEPARENT)) {
            assertThat(RequestTrace.current()).isEqualTo(TRACEPARENT);
        }

        assertThat(RequestTrace.current()).isNull();
    }

    @Test
    @DisplayName("finds the trace in the logs by its id")
    void id() {
        assertThat(RequestTrace.idOf(TRACEPARENT)).isEqualTo("0af7651916cd43dd8448eb211c80319c");
        assertThat(RequestTrace.idOf(null)).isNull();
        assertThat(RequestTrace.idOf("not a trace")).isNull();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "not a trace")
    @DisplayName("goes on without a trace when there was none")
    void none(String traceparent) {
        assertThat(RequestTrace.of(traceparent)).isEqualTo(Context.root());
    }
}
