package org.janus.modules.scim.domain.filter;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

import java.util.Arrays;
import java.util.Optional;

@Getter
@RequiredArgsConstructor
public enum Operator implements EnumValue {

    EQUAL("eq"),
    NOT_EQUAL("ne"),
    CONTAINS("co"),
    STARTS_WITH("sw"),
    ENDS_WITH("ew"),
    GREATER("gt"),
    GREATER_OR_EQUAL("ge"),
    LESS("lt"),
    LESS_OR_EQUAL("le");

    private final String value;

    public boolean needsText() {
        return this == CONTAINS || this == STARTS_WITH || this == ENDS_WITH;
    }

    public boolean needsOrder() {
        return this == GREATER || this == GREATER_OR_EQUAL || this == LESS || this == LESS_OR_EQUAL;
    }

    static Optional<Operator> of(String word) {
        return Arrays.stream(values()).filter(operator -> operator.value.equalsIgnoreCase(word)).findFirst();
    }
}
