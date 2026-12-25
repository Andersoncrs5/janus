package org.janus.modules.scim.domain.schema;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

@Getter
@RequiredArgsConstructor
public enum Returned implements EnumValue {

    ALWAYS("always"),
    NEVER("never"),
    DEFAULT("default");

    private final String value;
}
