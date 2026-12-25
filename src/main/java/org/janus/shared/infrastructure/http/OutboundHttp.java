package org.janus.shared.infrastructure.http;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import io.smallrye.faulttolerance.api.CircuitBreakerState;
import io.smallrye.faulttolerance.api.Guard;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.faulttolerance.exceptions.BulkheadException;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;
import org.eclipse.microprofile.faulttolerance.exceptions.TimeoutException;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.janus.shared.infrastructure.properties.OutboundProperties;

import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Sends requests to other systems, such as the applications that hear about logouts. A slow or a broken one costs
 * Janus little: no request takes long, not many wait for the same system, and one that does not work gets a pause.
 */
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class OutboundHttp {

    static final int LONGEST = 1024 * 1024;

    /**
     * How many of the last requests to a system say whether it works. It does not when half of them fail.
     */
    private static final int LAST_REQUESTS = 10;
    private static final double TOO_MANY_FAILURES = 0.5;
    private static final int AT_A_TIME = 20;
    private static final int WAITING = 100;
    private static final int MORE_ATTEMPTS = 2;

    private final OutboundProperties properties;
    private final Tracer tracer;
    private final MeterRegistry meters;

    private final ConcurrentMap<String, Guard> guards = new ConcurrentHashMap<>();
    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private interface BodyReader {
        String read(InputStream body, String host) throws IOException;
    }

    /**
     * Counts as a failure of the other system, but is an answer all the same.
     */
    private static final class ServerProblem extends IOException {

        private final transient OutboundAnswer answer;

        private ServerProblem(OutboundAnswer answer) {
            super("HTTP " + answer.status());
            this.answer = answer;
        }
    }

    /**
     * What only reads goes again when the other system has a problem.
     *
     * @param system what the metrics and the traces call it
     * @throws IOException when there is no answer. The message has no secrets
     */
    public OutboundAnswer send(String system, HttpRequest request) throws IOException {
        return observe(system, request, OutboundHttp::read);
    }

    /**
     * The same for who has nothing to say but the status. Nobody reads the rest, which may never end.
     */
    public int tell(String system, HttpRequest request) throws IOException {
        return observe(system, request, (_, _) -> "").status();
    }

    private static String read(InputStream body, String host) throws IOException {
        byte[] bytes = body.readNBytes(LONGEST + 1);
        if (bytes.length > LONGEST) {
            throw new IOException(host + " answered with more than 1 MB");
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private OutboundAnswer observe(String system, HttpRequest request, BodyReader reader) throws IOException {
        Span span = tracer.spanBuilder(request.method())
                .setSpanKind(SpanKind.CLIENT)
                .setAttribute("http.request.method", request.method())
                .setAttribute("server.address", request.uri().getHost())
                .setAttribute("peer.service", system)
                .startSpan();
        Timer.Sample time = Timer.start(meters);
        String outcome = "failed";
        try (Scope _ = span.makeCurrent()) {
            OutboundAnswer answer = guard(request, reader);
            outcome = String.valueOf(answer.status());
            span.setAttribute("http.response.status_code", answer.status());
            return answer;
        } catch (IOException problem) {
            span.setStatus(StatusCode.ERROR, String.valueOf(problem.getMessage()));
            throw problem;
        } finally {
            time.stop(meters.timer("janus.outbound.requests", "system", system, "outcome", outcome));
            span.end();
        }
    }

    private OutboundAnswer guard(HttpRequest request, BodyReader reader) throws IOException {
        String host = request.uri().getHost();
        boolean onlyReads = "GET".equals(request.method());
        Guard guard = guards.computeIfAbsent(request.uri().getAuthority() + (onlyReads ? " reads" : " writes"),
                _ -> guardOf(host, onlyReads));
        try {
            return guard.call(() -> sendOnce(request, reader), OutboundAnswer.class);
        } catch (ServerProblem problem) {
            return problem.answer;
        } catch (IOException problem) {
            throw problem.getMessage() == null ? new IOException(problem.toString(), problem) : problem;
        } catch (CircuitBreakerOpenException problem) {
            throw new IOException(host + " did not work the last times, and gets a pause", problem);
        } catch (TimeoutException problem) {
            throw new IOException(
                    host + " did not answer in " + properties.timeout().toSeconds() + " seconds", problem);
        } catch (BulkheadException problem) {
            throw new IOException("Too many requests wait for " + host, problem);
        } catch (InterruptedException problem) {
            Thread.currentThread().interrupt();
            throw new IOException("The application stops", problem);
        } catch (Exception problem) {
            throw new IOException(problem.toString(), problem);
        }
    }

    private Guard guardOf(String host, boolean onlyReads) {
        Guard.Builder guard = Guard.create()
                .withDescription("outbound " + host)
                .withBulkhead().limit(AT_A_TIME).queueSize(WAITING).enableSynchronousQueueing().done()
                .withTimeout().duration(properties.timeout().toMillis(), ChronoUnit.MILLIS).done()
                .withCircuitBreaker()
                .requestVolumeThreshold(LAST_REQUESTS)
                .failureRatio(TOO_MANY_FAILURES)
                .delay(properties.pause().toMillis(), ChronoUnit.MILLIS)
                .onStateChange(state -> tellAbout(host, state))
                .done();
        return onlyReads
                ? guard.withRetry()
                        .maxRetries(MORE_ATTEMPTS)
                        .delay(200, ChronoUnit.MILLIS)
                        .jitter(100, ChronoUnit.MILLIS)
                        .abortOn(CircuitBreakerOpenException.class)
                        .done().build()
                : guard.build();
    }

    private void tellAbout(String host, CircuitBreakerState state) {
        switch (state) {
            case OPEN -> log.warn("{} does not work, and gets a pause of {}", host, properties.pause());
            case HALF_OPEN -> log.info("The pause of {} is over", host);
            case CLOSED -> log.info("{} works again", host);
        }
    }

    private OutboundAnswer sendOnce(HttpRequest request, BodyReader reader) throws IOException, InterruptedException {
        HttpRequest.Builder traced = HttpRequest.newBuilder(request, (_, _) -> true);
        String trace = RequestTrace.current();
        if (trace != null) {
            traced.setHeader("traceparent", trace);
        }
        HttpResponse<InputStream> response = client.send(traced.build(), HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            OutboundAnswer answer = new OutboundAnswer(
                    response.statusCode(), reader.read(body, request.uri().getHost()));
            if (answer.status() >= 500) {
                throw new ServerProblem(answer);
            }
            return answer;
        }
    }
}
