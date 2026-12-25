package org.janus.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import jakarta.annotation.Nullable;
import org.janus.shared.infrastructure.http.OutboundAnswer;
import org.janus.shared.infrastructure.http.OutboundHttp;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.function.Function;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.mockito.Mockito.mock;

/**
 * Another system, in this process, that answers what the test wants and remembers what it was asked.
 */
public final class FakeSite implements AutoCloseable {

    public record Received(String method, URI uri, Headers headers, String body) {

        public Map<String, String> query() {
            return decoded(uri.getRawQuery());
        }

        public Map<String, String> form() {
            return decoded(body);
        }

        @Nullable
        public String header(String name) {
            return headers.getFirst(name);
        }

        private static Map<String, String> decoded(@Nullable String text) {
            Map<String, String> values = new LinkedHashMap<>();
            for (String pair : text == null || text.isEmpty() ? new String[0] : text.split("&")) {
                String[] parts = pair.split("=", 2);
                values.put(URLDecoder.decode(parts[0], UTF_8), URLDecoder.decode(parts[1], UTF_8));
            }
            return values;
        }
    }

    public record Reply(int status, Map<String, String> headers, Object body) {

        /**
         * @param body becomes JSON, unless it is a text
         */
        public static Reply of(int status, Object body) {
            return new Reply(status, Map.of("Content-Type", "application/json"), body);
        }

        public static Reply redirect(String location) {
            return new Reply(302, Map.of("Location", location), "");
        }
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpServer server;
    private final Map<String, Function<Received, Reply>> pages = new ConcurrentHashMap<>();
    private final List<Received> received = new CopyOnWriteArrayList<>();

    public FakeSite() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", this::serve);
        server.start();
    }

    private void serve(HttpExchange exchange) throws IOException {
        Received request = new Received(exchange.getRequestMethod(), exchange.getRequestURI(),
                exchange.getRequestHeaders(), new String(exchange.getRequestBody().readAllBytes(), UTF_8));
        received.add(request);
        Reply reply = pages.getOrDefault(request.uri().getPath(), _ -> Reply.of(404, "")).apply(request);
        byte[] body = reply.body() instanceof String text ? text.getBytes(UTF_8) : JSON.writeValueAsBytes(reply.body());
        reply.headers().forEach(exchange.getResponseHeaders()::set);
        exchange.sendResponseHeaders(reply.status(), body.length == 0 ? -1 : body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    public FakeSite on(String path, Function<Received, Reply> page) {
        pages.put(path, page);
        return this;
    }

    public FakeSite answer(String path, int status, Object body) {
        return on(path, _ -> Reply.of(status, body));
    }

    public String address() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    /**
     * @return what came for a path, the oldest first
     */
    public List<Received> received(String path) {
        return received.stream().filter(request -> request.uri().getPath().equals(path)).toList();
    }

    /**
     * @return the client of the application without what protects it from systems that do not work, which has tests of
     * its own
     */
    public static OutboundHttp http() {
        return mock(OutboundHttp.class, call -> {
            try (HttpClient client = HttpClient.newHttpClient()) {
                HttpResponse<String> answer =
                        client.send(call.getArgument(1), HttpResponse.BodyHandlers.ofString());
                return new OutboundAnswer(answer.statusCode(), answer.body());
            }
        });
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
