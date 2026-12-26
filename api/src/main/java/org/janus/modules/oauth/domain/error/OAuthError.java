package org.janus.modules.oauth.domain.error;

import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.result.Result;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Why an application does not get what it asks for, with the codes of OAuth 2.0 (RFC 6749, 7009 and 8707) and of OpenID
 * Connect. The status is for who asks without a browser.
 */
@RequiredArgsConstructor
public enum OAuthError {
    INVALID_REQUEST(400),
    INVALID_CLIENT(401),
    INVALID_GRANT(400),
    INVALID_TOKEN(401),
    INSUFFICIENT_SCOPE(403),
    UNAUTHORIZED_CLIENT(400),
    UNSUPPORTED_GRANT_TYPE(400),
    UNSUPPORTED_TOKEN_TYPE(400),
    INVALID_SCOPE(400),
    INVALID_TARGET(400),
    ACCESS_DENIED(400),
    UNSUPPORTED_RESPONSE_TYPE(400),
    REQUEST_NOT_SUPPORTED(400),
    REQUEST_URI_NOT_SUPPORTED(400),
    LOGIN_REQUIRED(400),
    CONSENT_REQUIRED(400),
    UNMET_AUTHENTICATION_REQUIREMENTS(400);

    /**
     * What the standard lets a description have.
     */
    private static final Pattern NOT_ALLOWED = Pattern.compile("[^\\x20-\\x21\\x23-\\x5B\\x5D-\\x7E]");

    private final int status;

    /**
     * @param description for who writes the application
     */
    public <T> Result<T> because(String description) {
        return Result.<T>failure(NOT_ALLOWED.matcher(description).replaceAll("?"), status)
                .withCode(name().toLowerCase(Locale.ROOT));
    }
}
