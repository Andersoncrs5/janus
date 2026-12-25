package org.janus.modules.scim.domain.schema;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

@Getter
@RequiredArgsConstructor
public enum AttributeType implements EnumValue {

    STRING("string"),
    BOOLEAN("boolean"),
    DATE_TIME("dateTime"),
    REFERENCE("reference"),
    COMPLEX("complex");

    private final String value;
}
