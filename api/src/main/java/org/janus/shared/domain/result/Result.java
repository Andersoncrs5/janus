package org.janus.shared.domain.result;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.With;

import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The outcome of an operation: a value, or the reasons why there is none.
 * The status follows HTTP, so every adapter reads an outcome the same way.
 */
@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public final class Result<T> {

    private final T data;
    private final int status;

    /**
     * Why there is no value, or {@code null} in a success.
     */
    private final String error;

    /**
     * What is wrong with each field, when the input is invalid.
     */
    private final List<FieldError> fieldErrors;

    /**
     * Tells a failure from others with the same status, or is {@code null} when the status says enough.
     */
    @With
    private final String code;

    /**
     * How long to wait before trying again, or {@code null} when it does not depend on the time.
     */
    private final Duration retryAfter;

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> ok(T data) {
        return success(data, 200);
    }

    public static <T> Result<T> created(T data) {
        return success(data, 201);
    }

    /**
     * The operation goes on after the answer.
     */
    public static <T> Result<T> accepted() {
        return success(null, 202);
    }

    public static <T> Result<T> noContent() {
        return success(null, 204);
    }

    public static <T> Result<T> badRequest(String error) {
        return failure(error, 400);
    }

    public static <T> Result<T> unauthorized(String error) {
        return failure(error, 401);
    }

    public static <T> Result<T> forbidden(String error) {
        return failure(error, 403);
    }

    public static <T> Result<T> notFound(String error) {
        return failure(error, 404);
    }

    public static <T> Result<T> conflict(String error) {
        return failure(error, 409);
    }

    public static <T> Result<T> tooManyRequests(String error, Duration retryAfter) {
        return new Result<>(null, 429, error, List.of(), null, retryAfter);
    }

    public static <T> Result<T> invalid(String error, List<FieldError> fieldErrors) {
        return new Result<>(null, 400, error, List.copyOf(fieldErrors), null, null);
    }

    public static <T> Result<T> failure(String error, int status) {
        return new Result<>(null, status, error, List.of(), null, null);
    }

    private static <T> Result<T> success(T data, int status) {
        return new Result<>(data, status, null, List.of(), null, null);
    }

    public boolean isSuccess() {
        return error == null;
    }

    public boolean isFailure() {
        return !isSuccess();
    }

    /**
     * Repeats this failure as the answer of an operation that returns something else.
     */
    public <R> Result<R> asFailure() {
        if (isSuccess()) {
            throw new IllegalStateException("A success cannot be repeated as a failure");
        }
        return new Result<>(null, status, error, fieldErrors, code, retryAfter);
    }

    public <R> Result<R> map(Function<? super T, ? extends R> mapper) {
        return isFailure() ? asFailure() : success(data == null ? null : mapper.apply(data), status);
    }

    /**
     * @return the same outcome with something else to say, also when this one has nothing to say
     */
    public <R> Result<R> withData(R other) {
        return isFailure() ? asFailure() : success(other, status);
    }

    public <R> Result<R> flatMap(Function<? super T, Result<R>> next) {
        return isFailure() ? asFailure() : next.apply(data);
    }

    /**
     * Does something else after a success. The result stays the same.
     */
    public Result<T> onSuccess(Consumer<? super T> action) {
        if (isSuccess()) {
            action.accept(data);
        }
        return this;
    }
}
