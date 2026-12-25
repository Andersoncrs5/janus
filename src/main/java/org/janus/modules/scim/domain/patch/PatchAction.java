package org.janus.modules.scim.domain.patch;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

import java.util.Arrays;
import java.util.Optional;

@Getter
@RequiredArgsConstructor
public enum PatchAction implements EnumValue {

    ADD("add"),
    REPLACE("replace"),
    REMOVE("remove");

    private final String value;

    /**
     * Some systems write it with capital letters.
     */
    public static Optional<PatchAction> of(String word) {
        return Arrays.stream(values()).filter(action -> action.value.equalsIgnoreCase(word)).findFirst();
    }
}
