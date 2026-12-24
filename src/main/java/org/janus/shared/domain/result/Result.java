package org.janus.shared.domain.result;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;
import java.util.function.Function;

/**
 * The outcome of an operation: a value, or the reasons why there is none.
 * The status follows HTTP, so every adapter reads an outcome the same way.
 */
@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public final class Result<T> {

    private final T data;
    private final List<String> errors;
    private final int status;

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(data, List.of(), 200);
    }

    public static <T> Result<T> created(T data) {
        return new Result<>(data, List.of(), 201);
    }

    public static <T> Result<T> noContent() {
        return new Result<>(null, List.of(), 204);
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

    public static <T> Result<T> failure(String error, int status) {
        return failure(List.of(error), status);
    }

    public static <T> Result<T> failure(List<String> errors, int status) {
        return new Result<>(null, List.copyOf(errors), status);
    }

    public boolean isSuccess() {
        return errors.isEmpty();
    }

    public boolean isFailure() {
        return !isSuccess();
    }

    /**
     * @return the first error, or an empty text when there is none
     */
    public String getFirstError() {
        return errors.isEmpty() ? "" : errors.getFirst();
    }

    /**
     * Repeats this failure as the answer of an operation that returns something else.
     */
    public <R> Result<R> asFailure() {
        if (isSuccess()) {
            throw new IllegalStateException("A success cannot be repeated as a failure");
        }
        return new Result<>(null, errors, status);
    }

    public <R> Result<R> map(Function<? super T, ? extends R> mapper) {
        return isFailure() ? asFailure() : new Result<>(data == null ? null : mapper.apply(data), errors, status);
    }

    public <R> Result<R> flatMap(Function<? super T, Result<R>> next) {
        return isFailure() ? asFailure() : next.apply(data);
    }
}
