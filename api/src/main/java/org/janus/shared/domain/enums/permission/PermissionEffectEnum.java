package org.janus.shared.domain.enums.permission;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

@Getter
@RequiredArgsConstructor
public enum PermissionEffectEnum implements EnumValue {
    ALLOW("allow"),
    DENY("deny");

    private final String value;
}
