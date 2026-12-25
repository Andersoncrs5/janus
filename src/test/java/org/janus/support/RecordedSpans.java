package org.janus.support;

import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.trace.ReadWriteSpan;
import io.opentelemetry.sdk.trace.ReadableSpan;
import io.opentelemetry.sdk.trace.SpanProcessor;
import io.opentelemetry.sdk.trace.data.SpanData;
import jakarta.inject.Singleton;
import org.awaitility.Awaitility;

import java.time.Duration;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Predicate;

/** What the application would tell a collector of traces. */
@Singleton
public class RecordedSpans implements SpanProcessor {

    private final Queue<SpanData> spans = new ConcurrentLinkedQueue<>();

    /** Waits for it, because a span ends after the answer left. */
    public SpanData find(Predicate<SpanData> wanted) {
        return Awaitility.await().atMost(Duration.ofSeconds(5)).until(
                () -> spans.stream().filter(wanted).findFirst().orElse(null), Objects::nonNull);
    }

    @Override
    public void onStart(Context parent, ReadWriteSpan span) {
        // Only what ended is told
    }

    @Override
    public boolean isStartRequired() {
        return false;
    }

    @Override
    public void onEnd(ReadableSpan span) {
        spans.add(span.toSpanData());
    }

    @Override
    public boolean isEndRequired() {
        return true;
    }
}
