package org.janus.modules.oauth.domain.client;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

@Getter
@RequiredArgsConstructor
public enum ClientType implements EnumValue {
    /** Has a server, which keeps a secret. */
    CONFIDENTIAL("confidential"),
    /** Runs on the device of the user, such as an app or a page, where nothing is a secret. */
    PUBLIC("public");

    private final String value;
}
