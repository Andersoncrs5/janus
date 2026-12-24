package org.janus.modules.authentication.domain.session;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * A way to prove who one is, with its name in RFC 8176.
 */
@Getter
@RequiredArgsConstructor
public enum AuthenticationMethod {

    PASSWORD("pwd", false),
    ONE_TIME_CODE("otp", false),
    PASSKEY("pop", true);

    private final String reference;

    /**
     * Whether it is worth two factors: the user has something, and it recognizes them before it is used.
     */
    private final boolean multiFactor;
}
