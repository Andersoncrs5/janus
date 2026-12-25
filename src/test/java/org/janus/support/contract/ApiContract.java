package org.janus.support.contract;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.test.junit.callback.QuarkusTestBeforeEachCallback;
import io.quarkus.test.junit.callback.QuarkusTestMethodContext;
import io.restassured.RestAssured;
import io.restassured.filter.Filter;
import io.restassured.filter.FilterContext;
import io.restassured.response.Response;
import io.restassured.specification.FilterableRequestSpecification;
import io.restassured.specification.FilterableResponseSpecification;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Compares every answer that a test gets from the API with what its description promises. Each test of an endpoint
 * proves the documentation too, without knowing it.
 */
public class ApiContract implements QuarkusTestBeforeEachCallback, Filter {

    /**
     * What the server says before any endpoint: the method, the kind of the answer or the size of the body are wrong.
     */
    private static final Set<Integer> BEFORE_THE_ENDPOINT = Set.of(405, 406, 413);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static boolean isOn;

    @Override
    public void beforeEach(QuarkusTestMethodContext context) {
        isOn = Stream.<Class<?>>iterate(context.getTestInstance().getClass(), Objects::nonNull, Class::getEnclosingClass)
                .noneMatch(type -> type.isAnnotationPresent(OutsideTheContract.class));
        if (RestAssured.filters().stream().noneMatch(ApiContract.class::isInstance)) {
            RestAssured.filters(this);
        }
    }

    @Override
    public Response filter(
            FilterableRequestSpecification request, FilterableResponseSpecification expected, FilterContext context) {
        Response response = context.next(request, expected);
        if (isOn && !BEFORE_THE_ENDPOINT.contains(response.statusCode())) {
            String path = URI.create(request.getURI()).getRawPath();
            ApiDocument document = ApiDocument.read();
            document.find(request.getMethod(), path)
                    .ifPresent(operation -> check(document, operation, response));
        }
        return response;
    }

    private static void check(ApiDocument document, ApiDocument.Operation operation, Response response) {
        String answer = operation + " answered " + response.statusCode();
        JsonNode promised = document.resolve(operation.responses().path(String.valueOf(response.statusCode())));
        assertThat(promised.isMissingNode())
                .as("%s, which its description does not have: %s", answer, response.asString())
                .isFalse();
        String kind = response.contentType() == null ? "" : response.contentType().replaceAll("\\s*;.*", "");
        JsonNode content = promised.path("content");
        if (kind.isEmpty() || content.isMissingNode()) {
            assertThat(response.asString()).as("the body of %s, which its description does not have", answer).isEmpty();
            return;
        }
        assertThat(content.has(kind)).as("%s with a body of the kind %s, not of %s", answer, kind, content).isTrue();
        if (kind.endsWith("json")) {
            // In NDJSON each line is a document, and there may be none
            Stream<String> documents = kind.equals("application/x-ndjson")
                    ? response.asString().lines() : Stream.of(response.asString());
            List<String> differences = documents
                    .flatMap(text -> new SchemaDifferences(document)
                            .find(read(text), content.path(kind).path("schema")).stream())
                    .toList();
            assertThat(differences).as("differences between what %s and its description", answer).isEmpty();
        }
    }

    private static JsonNode read(String text) {
        try {
            return JSON.readTree(text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
