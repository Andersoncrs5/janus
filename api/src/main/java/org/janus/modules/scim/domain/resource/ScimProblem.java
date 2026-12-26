package org.janus.modules.scim.domain.resource;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.result.Result;

import java.util.Arrays;
import java.util.Optional;

/**
 * What went wrong, in the words of RFC 7644, section 3.12.
 */
@Getter
@RequiredArgsConstructor
public enum ScimProblem implements EnumValue {

    INVALID_FILTER("invalidFilter"),
    INVALID_PATH("invalidPath"),
    INVALID_SYNTAX("invalidSyntax"),
    INVALID_VALUE("invalidValue"),
    MUTABILITY("mutability"),
    NO_TARGET("noTarget"),
    UNIQUENESS("uniqueness");

    private final String value;

    public <T> Result<T> because(String detail) {
        return Result.<T>badRequest(detail).withCode(value);
    }

    public static Optional<ScimProblem> of(@Nullable String code) {
        return Arrays.stream(values()).filter(problem -> problem.value.equals(code)).findFirst();
    }
}
