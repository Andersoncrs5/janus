package org.janus.modules.identity.domain.link;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

/**
 * What a link lets its reader do.
 */
@Getter
@RequiredArgsConstructor
public enum LinkPurpose implements EnumValue {
    CHOOSE_PASSWORD("choose_password"),
    CONFIRM_EMAIL("confirm_email");

    private final String value;
}
