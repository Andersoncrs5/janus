package org.janus.support.contract;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.restassured.RestAssured;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The description of the API that Janus gives away, as the tests read it.
 */
public final class ApiDocument {

    private static final List<String> METHODS = List.of("get", "post", "put", "patch", "delete");
    private static ApiDocument current;

    private final JsonNode root;
    private final List<Operation> operations = new ArrayList<>();

    private ApiDocument(JsonNode root) {
        this.root = root;
        for (Map.Entry<String, JsonNode> path : root.path("paths").properties()) {
            for (Map.Entry<String, JsonNode> operation : path.getValue().properties()) {
                if (METHODS.contains(operation.getKey())) {
                    operations.add(new Operation(
                            operation.getKey().toUpperCase(Locale.ROOT), path.getKey(), operation.getValue()));
                }
            }
        }
        // A path that says it all wins over one with a parameter in the same place
        operations.sort(Comparator.comparingLong(operation -> operation.path().chars().filter(c -> c == '{').count()));
    }

    /**
     * Reads it from the application under test, once.
     */
    public static synchronized ApiDocument read() {
        if (current == null) {
            URI address = URI.create("http://localhost:" + RestAssured.port + "/q/openapi?format=json");
            try (HttpClient client = HttpClient.newHttpClient()) {
                HttpResponse<String> response = client.send(
                        HttpRequest.newBuilder(address).build(), HttpResponse.BodyHandlers.ofString());
                current = new ApiDocument(new ObjectMapper().readTree(response.body()));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
        return current;
    }

    public List<Operation> operations() {
        return operations;
    }

    public Optional<Operation> find(String method, String path) {
        return operations.stream()
                .filter(operation -> operation.method().equals(method) && operation.matches(path))
                .findFirst();
    }

    public JsonNode schemas() {
        return root.path("components").path("schemas");
    }

    public JsonNode root() {
        return root;
    }

    /**
     * Follows the references of the document.
     */
    public JsonNode resolve(JsonNode node) {
        JsonNode found = node;
        while (found.has("$ref")) {
            found = root.at(found.path("$ref").asText().substring(1));
        }
        return found;
    }

    public record Operation(String method, String path, JsonNode description) {

        public JsonNode responses() {
            return description.path("responses");
        }

        boolean matches(String requested) {
            String expression = String.join("/", Arrays.stream(path.split("/"))
                    .map(part -> part.startsWith("{") ? "[^/]+" : Pattern.quote(part))
                    .toList());
            return requested.matches(expression + "/?");
        }

        @Override
        public String toString() {
            return method + " " + path;
        }
    }
}
