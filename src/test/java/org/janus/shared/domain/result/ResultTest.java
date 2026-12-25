package org.janus.shared.domain.result;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@Tag("unit")
@DisplayName("Result")
class ResultTest {

    static Stream<Arguments> successes() {
        return Stream.of(
                arguments(Result.ok(), null, 200),
                arguments(Result.ok("value"), "value", 200),
                arguments(Result.ok(3), 3, 200),
                arguments(Result.created("value"), "value", 201),
                arguments(Result.accepted(), null, 202),
                arguments(Result.noContent(), null, 204));
    }

    @ParameterizedTest
    @MethodSource("successes")
    @DisplayName("a success carries its value and no error")
    void success(Result<?> result, Object data, int status) {
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.isFailure()).isFalse();
        assertThat(result.getData()).isEqualTo(data);
        assertThat(result.getStatus()).isEqualTo(status);
        assertThat(result.getError()).isNull();
        assertThat(result.getFieldErrors()).isEmpty();
    }

    static Stream<Arguments> failures() {
        return Stream.of(
                arguments(Result.badRequest("why"), 400),
                arguments(Result.unauthorized("why"), 401),
                arguments(Result.forbidden("why"), 403),
                arguments(Result.notFound("why"), 404),
                arguments(Result.conflict("why"), 409),
                arguments(Result.failure("why", 423), 423));
    }

    @ParameterizedTest
    @MethodSource("failures")
    @DisplayName("a failure carries its reason and no value")
    void failure(Result<?> result, int status) {
        assertThat(result.isFailure()).isTrue();
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getData()).isNull();
        assertThat(result.getStatus()).isEqualTo(status);
        assertThat(result.getError()).isEqualTo("why");
    }

    @Test
    @DisplayName("a failure can be repeated as the answer of another operation")
    void repeatsFailure() {
        List<FieldError> fields = List.of(new FieldError("password", "is too short"));
        Result<Integer> other = Result.<String>invalid("Weak password", fields).asFailure();

        assertThat(other)
                .returns(400, Result::getStatus)
                .returns("Weak password", Result::getError)
                .returns(fields, Result::getFieldErrors);
    }

    @Test
    @DisplayName("a failure keeps its name and how long to wait wherever it goes")
    void namedFailure() {
        Result<String> failure =
                Result.<String>tooManyRequests("why", Duration.ofSeconds(30)).withCode("too_many_attempts");

        assertThat(List.of(failure, failure.asFailure(), failure.map(String::length),
                failure.flatMap(value -> Result.ok(1)))).allSatisfy(result -> {
            assertThat(result.getStatus()).isEqualTo(429);
            assertThat(result.getError()).isEqualTo("why");
            assertThat(result.getCode()).isEqualTo("too_many_attempts");
            assertThat(result.getRetryAfter()).isEqualTo(Duration.ofSeconds(30));
        });
        assertThat(Result.notFound("why"))
                .returns(null, Result::getCode)
                .returns(null, Result::getRetryAfter);
    }

    @Test
    @DisplayName("a success is never repeated as a failure")
    void refusesToHideSuccess() {
        assertThatThrownBy(() -> Result.ok("value").asFailure()).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("map converts the value, keeps the status and leaves failures alone")
    void maps() {
        assertThat(Result.created("four").map(String::length))
                .returns(4, Result::getData)
                .returns(201, Result::getStatus);
        assertThat(Result.<String>notFound("why").map(String::length))
                .returns(404, Result::getStatus)
                .returns("why", Result::getError);
        assertThat(Result.<String>noContent().map(String::length).getData()).isNull();
    }

    @Test
    @DisplayName("can say something else after a success that had nothing to say, and leaves failures alone")
    void saysSomethingElse() {
        assertThat(Result.<Void>ok().withData("deleted")).returns("deleted", Result::getData);
        assertThat(Result.created(4).withData("four"))
                .returns("four", Result::getData)
                .returns(201, Result::getStatus);
        assertThat(Result.<Void>notFound("why").withData("deleted"))
                .returns(null, Result::getData)
                .returns("why", Result::getError);
    }

    @Test
    @DisplayName("flatMap runs the next operation only after a success")
    void chains() {
        assertThat(Result.ok(2).flatMap(value -> Result.created(value * 2)))
                .returns(4, Result::getData)
                .returns(201, Result::getStatus);
        assertThat(Result.<Integer>conflict("why").flatMap(value -> Result.created(value * 2)).getStatus())
                .isEqualTo(409);
    }

    @Test
    @DisplayName("onSuccess does something else after a success, and the result stays the same")
    void afterSuccess() {
        List<Integer> seen = new ArrayList<>();
        Result<Integer> success = Result.created(2);
        Result<Integer> failure = Result.conflict("why");

        assertThat(success.onSuccess(seen::add)).isSameAs(success);
        assertThat(failure.onSuccess(seen::add)).isSameAs(failure);
        assertThat(seen).containsExactly(2);
    }
}
