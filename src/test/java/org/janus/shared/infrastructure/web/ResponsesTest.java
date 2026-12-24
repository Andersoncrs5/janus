package org.janus.shared.infrastructure.web;

import jakarta.ws.rs.core.Response;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Responses")
class ResponsesTest {

    @Test
    @DisplayName("wraps the converted value of a success and keeps its status")
    void wrapsSuccess() {
        try (Response response = Responses.of(Result.created(20), n -> "number " + n, "Created")) {
            assertThat(response.getStatus()).isEqualTo(201);
            assertThat(response.getEntity()).isInstanceOfSatisfying(ResponseHTTP.class, body -> {
                assertThat(body.data()).isEqualTo("number 20");
                assertThat(body.message()).isEqualTo("Created");
                assertThat(body.success()).isTrue();
                assertThat(body.timestamp()).isNotNull();
            });
        }
    }

    @Test
    @DisplayName("does not call the converter when there is no value")
    void skipsConverterWithoutValue() {
        Result<Integer> empty = Result.success();

        try (Response response = Responses.of(empty, n -> n.toString(), "Done")) {
            assertThat(response.getStatus()).isEqualTo(200);
            assertThat(((ResponseHTTP<?>) response.getEntity()).data()).isNull();
        }
    }

    @Test
    @DisplayName("sends no body with 204")
    void sendsNoBodyWithNoContent() {
        try (Response response = Responses.of(Result.noContent(), "Removed")) {
            assertThat(response.getStatus()).isEqualTo(204);
            assertThat(response.hasEntity()).isFalse();
        }
    }

    @Test
    @DisplayName("returns a page without the envelope, with converted items")
    void returnsPage() {
        Result<Page<Integer>> page = Result.ok(Page.of(List.of(1, 2), 7, 0, 2));

        try (Response response = Responses.page(page, n -> n * 10)) {
            assertThat(response.getStatus()).isEqualTo(200);
            assertThat(response.getEntity()).isInstanceOfSatisfying(Page.class, body -> {
                assertThat(body.getContent()).isEqualTo(List.of(10, 20));
                assertThat(body.getTotalElements()).isEqualTo(7);
            });
        }
    }

    @ParameterizedTest(name = "{0} -> {1}, {2}")
    @CsvSource({
            "400, Bad Request, bad_request",
            "403, Forbidden, forbidden",
            "404, Not Found, not_found",
            "409, Conflict, conflict",
            "429, Too Many Requests, too_many_requests",
            "500, Internal Server Error, internal_server_error",
    })
    @DisplayName("answers a failure as problem+json")
    void answersFailureAsProblem(int status, String title, String code) {
        try (Response response = Responses.of(Result.failure("what went wrong", status), "never used")) {
            assertThat(response.getStatus()).isEqualTo(status);
            assertThat(response.getMediaType()).hasToString("application/problem+json");
            assertThat(response.getEntity()).isInstanceOfSatisfying(Problem.class, problem -> {
                assertThat(problem.status()).isEqualTo(status);
                assertThat(problem.title()).isEqualTo(title);
                assertThat(problem.code()).isEqualTo(code);
                assertThat(problem.detail()).isEqualTo("what went wrong");
                assertThat(problem.errors()).isNull();
            });
        }
    }
}
