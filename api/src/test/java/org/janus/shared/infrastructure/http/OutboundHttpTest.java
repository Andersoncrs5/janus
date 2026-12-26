package org.janus.shared.infrastructure.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.awaitility.Awaitility;
import org.janus.shared.infrastructure.properties.OutboundProperties;
import org.janus.support.CapturedLog;
import org.janus.support.ConfigMappings;
import org.janus.support.RecordedSpans;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;
import static org.awaitility.Awaitility.await;

@QuarkusTest
@Tag("integration")
@DisplayName("OutboundHttp")
class OutboundHttpTest {

    private static final Duration PAUSE = Duration.ofSeconds(1);

    @Inject
    Tracer tracer;

    @Inject
    RecordedSpans spans;

    private final MeterRegistry meters = new SimpleMeterRegistry();
    private final AtomicInteger requests = new AtomicInteger();
    private final CountDownLatch end = new CountDownLatch(1);

    private OutboundHttp http;
    private HttpServer system;

    @BeforeEach
    void start() throws IOException {
        http = new OutboundHttp(ConfigMappings.of(OutboundProperties.class, Map.of(
                "janus.outbound.timeout", "PT1S", "janus.outbound.pause", PAUSE.toString())), tracer, meters);
        system = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        system.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        system.start();
    }

    @AfterEach
    void stop() {
        end.countDown();
        system.stop(0);
    }

    /**
     * @param statuses the answers, one after the other. The last one stays
     */
    private void answers(Integer... statuses) {
        system.createContext("/", exchange -> {
            int request = requests.getAndIncrement();
            answer(exchange, statuses[Math.min(request, statuses.length - 1)], "answer " + (request + 1));
        });
    }

    private static void answer(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private HttpRequest get() {
        return HttpRequest.newBuilder(address()).build();
    }

    private HttpRequest post() {
        return HttpRequest.newBuilder(address()).POST(BodyPublishers.ofString("hello")).build();
    }

    private URI address() {
        return URI.create("http://localhost:" + system.getAddress().getPort() + "/some/path?token=secret");
    }

    @Test
    @DisplayName("gives the answer, whatever its status says")
    void answer() throws IOException {
        answers(200, 404);

        assertThat(http.send("test", get()))
                .returns(200, OutboundAnswer::status)
                .returns("answer 1", OutboundAnswer::body)
                .returns(true, OutboundAnswer::isGood);
        assertThat(http.send("test", get()))
                .returns(404, OutboundAnswer::status)
                .returns(false, OutboundAnswer::isGood);
        assertThat(requests).hasValue(2);
    }

    @Test
    @DisplayName("reads again when the other system had a problem")
    void triesAgain() throws IOException {
        answers(503, 500, 200);

        assertThat(http.send("test", get()))
                .returns(200, OutboundAnswer::status)
                .returns("answer 3", OutboundAnswer::body);
    }

    @Test
    @DisplayName("does not read again for ever")
    void givesUp() throws IOException {
        answers(503);

        assertThat(http.send("test", get()).status()).isEqualTo(503);
        assertThat(requests).hasValue(3);
    }

    @Test
    @DisplayName("sends only once what may change something there")
    void onlyOnce() throws IOException {
        answers(503, 200);

        assertThat(http.send("test", post()).status()).isEqualTo(503);
        assertThat(requests).hasValue(1);
    }

    @Test
    @DisplayName("goes nowhere else")
    void redirect() throws IOException {
        system.createContext("/", exchange -> {
            requests.incrementAndGet();
            exchange.getResponseHeaders().set("Location", "/elsewhere");
            answer(exchange, 302, "");
        });

        assertThat(http.send("test", get()).status()).isEqualTo(302);
        assertThat(requests).hasValue(1);
    }

    @Test
    @DisplayName("does not wait for ever, neither for an answer nor for its end")
    void slow() {
        system.createContext("/silent", _ -> await(end));
        system.createContext("/endless", exchange -> {
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().write('x');
            exchange.getResponseBody().flush();
            await(end);
        });

        for (String path : List.of("/silent", "/endless")) {
            HttpRequest request = HttpRequest.newBuilder(address().resolve(path))
                    .POST(BodyPublishers.noBody()).build();
            assertThat(CompletableFuture.supplyAsync(() -> problemOf(request)))
                    .succeedsWithin(Duration.ofSeconds(5), STRING)
                    .isEqualTo("localhost did not answer in 1 seconds");
        }
    }

    private String problemOf(HttpRequest request) {
        try {
            return "HTTP " + http.send("test", request).status();
        } catch (IOException problem) {
            return problem.getMessage();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    @DisplayName("does not wait for the end of an answer when only the status matters")
    void onlyStatus() {
        system.createContext("/", exchange -> {
            exchange.sendResponseHeaders(202, 0);
            exchange.getResponseBody().write('x');
            exchange.getResponseBody().flush();
            await(end);
        });

        assertThatCode(() -> assertThat(http.tell("test", post())).isEqualTo(202)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("does not read more than anybody has to say")
    void tooLong() {
        system.createContext("/", exchange -> answer(exchange, 200, "x".repeat(OutboundHttp.LONGEST + 1)));

        assertThat(problemOf(post())).isEqualTo("localhost answered with more than 1 MB");
    }

    @Test
    @DisplayName("gives a system that does not work a pause, tries it again after it, and leaves the others alone")
    void circuitBreaker() throws IOException {
        answers(503);
        HttpServer other = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        other.createContext("/", exchange -> answer(exchange, 200, "fine"));
        other.start();

        for (int i = 0; i < 10; i++) {
            assertThat(http.send("test", post()).status()).isEqualTo(503);
        }

        try (CapturedLog log = new CapturedLog(OutboundHttp.class)) {
            assertThat(problemOf(post())).isEqualTo("localhost did not work the last times, and gets a pause");
            assertThat(requests).as("nobody asked it").hasValue(10);
            HttpRequest toOther = HttpRequest.newBuilder(URI.create("http://localhost:" + other.getAddress().getPort()))
                    .POST(BodyPublishers.noBody()).build();
            assertThat(http.send("test", toOther).body()).isEqualTo("fine");

            system.removeContext("/");
            answers(200);
            Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> problemOf(post()).equals("HTTP 200"));
            assertThat(log.lines()).anyMatch(line -> line.contains("localhost works again"));
        } finally {
            other.stop(0);
        }
    }

    @Test
    @DisplayName("says how long the others take, and how often they fail")
    void metrics() throws IOException {
        answers(200);
        http.send("test", get());
        system.stop(0);
        assertThat(problemOf(post())).contains("ConnectException");

        assertThat(meters.timer("janus.outbound.requests", "system", "test", "outcome", "200").count()).isOne();
        assertThat(meters.timer("janus.outbound.requests", "system", "test", "outcome", "failed").count()).isOne();
    }

    @Test
    @DisplayName("shows the request in the trace, without the secrets of its address, and the other system goes on")
    void trace() throws IOException {
        List<String> received = new CopyOnWriteArrayList<>();
        system.createContext("/", exchange -> {
            received.add(exchange.getRequestHeaders().getFirst("traceparent"));
            answer(exchange, 200, "");
        });

        Span request = tracer.spanBuilder("a request that needs the other system").startSpan();
        try (Scope _ = request.makeCurrent()) {
            http.send("trace-test", get());
        }

        SpanData span = spans.find(candidate -> "trace-test".equals(
                candidate.getAttributes().get(AttributeKey.stringKey("peer.service"))));
        assertThat(span.getParentSpanId()).isEqualTo(request.getSpanContext().getSpanId());
        assertThat(span.getKind()).isEqualTo(SpanKind.CLIENT);
        assertThat(span.getName()).isEqualTo("GET");
        assertThat(span.getAttributes().get(AttributeKey.longKey("http.response.status_code"))).isEqualTo(200);
        assertThat(span.getAttributes().toString()).contains("localhost").doesNotContain("secret");
        assertThat(received).singleElement(STRING)
                .startsWith("00-" + span.getTraceId() + "-" + span.getSpanId() + "-");
    }
}
