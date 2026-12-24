package org.janus.modules.authentication.domain.session;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * A way to prove who one is, with its name in RFC 8176.
 */
@Getter
@RequiredArgsConstructor
public enum AuthenticationMethod {

    PASSWORD("pwd"),
    ONE_TIME_CODE("otp");

    private final String reference;
}
