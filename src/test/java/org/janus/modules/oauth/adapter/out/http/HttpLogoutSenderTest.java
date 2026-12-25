package org.janus.modules.oauth.adapter.out.http;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;

@DisplayName("HttpLogoutSender")
class HttpLogoutSenderTest {

    private static final Duration PATIENCE = Duration.ofSeconds(2);

    private final HttpLogoutSender sender = new HttpLogoutSender(PATIENCE);
    private final CountDownLatch end = new CountDownLatch(1);
    private HttpServer application;

    @BeforeEach
    void start() throws IOException {
        application = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        application.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        application.start();
    }

    @AfterEach
    void stop() {
        end.countDown();
        application.stop(0);
    }

    private String url(String path) {
        return "http://localhost:" + application.getAddress().getPort() + path;
    }

    private void answers(String path, HttpHandler handler) {
        application.createContext(path, handler);
    }

    private static HttpHandler status(int status) {
        return exchange -> {
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        };
    }

    @Test
    @DisplayName("sends the token in a form")
    void sends() {
        List<String> received = new CopyOnWriteArrayList<>();
        answers("/logged-out", exchange -> {
            received.add(exchange.getRequestMethod());
            received.add(exchange.getRequestHeaders().getFirst("Content-Type"));
            received.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            status(200).handle(exchange);
        });

        assertThat(sender.send(url("/logged-out"), "ey.J+/=")).isEmpty();

        assertThat(received).containsExactly(
                "POST", "application/x-www-form-urlencoded", "logout_token=ey.J%2B%2F%3D");
    }

    @ParameterizedTest
    @CsvSource({"204, true", "400, false", "404, false", "503, false"})
    @DisplayName("believes only an application that says that it took the token")
    void answers(int status, boolean taken) {
        answers("/logged-out", status(status));

        assertThat(sender.send(url("/logged-out"), "token"))
                .isEqualTo(taken ? Optional.empty() : Optional.of("HTTP " + status));
    }

    @Test
    @DisplayName("sends the token to nobody else")
    void redirect() {
        AtomicBoolean followed = new AtomicBoolean();
        answers("/elsewhere", exchange -> {
            followed.set(true);
            status(200).handle(exchange);
        });
        answers("/logged-out", exchange -> {
            exchange.getResponseHeaders().set("Location", url("/elsewhere"));
            status(307).handle(exchange);
        });

        assertThat(sender.send(url("/logged-out"), "token")).contains("HTTP 307");
        assertThat(followed).isFalse();
    }

    @Test
    @DisplayName("tells when nobody is there, or nobody answers")
    void silence() {
        answers("/logged-out", exchange -> await());

        assertThat(sender.send(url("/logged-out"), "token")).get(as(STRING)).contains("timed out");

        application.stop(0);
        assertThat(sender.send(url("/logged-out"), "token")).get(as(STRING)).contains("ConnectException");
    }

    @Test
    @DisplayName("does not wait for the end of an answer that it does not need")
    void endlessAnswer() {
        answers("/logged-out", exchange -> {
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().write('x');
            exchange.getResponseBody().flush();
            await();
        });

        assertThat(CompletableFuture.supplyAsync(() -> sender.send(url("/logged-out"), "token")))
                .succeedsWithin(PATIENCE).isEqualTo(Optional.empty());
    }

    private void await() {
        try {
            end.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
