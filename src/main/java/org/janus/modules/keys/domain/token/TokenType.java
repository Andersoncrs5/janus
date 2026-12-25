package org.janus.modules.keys.domain.token;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * What a token is for. It goes in the header, so that a token of one kind is never taken for another.
 */
@Getter
@RequiredArgsConstructor
public enum TokenType {

    /**
     * RFC 9068.
     */
    ACCESS("at+jwt"),

    /**
     * OpenID Connect Core 1.0.
     */
    ID("JWT"),

    /**
     * OpenID Connect Back-Channel Logout 1.0.
     */
    LOGOUT("logout+jwt");

    private final String header;
}
