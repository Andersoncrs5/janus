package org.janus.modules.oauth.domain.login;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

import java.util.Optional;

/**
 * How the browser takes the answer to the application (OAuth 2.0 Multiple Response Type Encoding Practices, and OAuth
 * 2.0 Form Post Response Mode).
 */
@Getter
@RequiredArgsConstructor
public enum ResponseMode implements EnumValue {
    /**
     * In the address, after the question mark.
     */
    QUERY("query"),
    /**
     * In the address, after the number sign. The browser does not send this part to any server.
     */
    FRAGMENT("fragment"),
    /**
     * In a form, so that it is not in the history of the browser nor in the logs of a server.
     */
    FORM_POST("form_post");

    private final String value;

    /**
     * @param text        what the application says, if it does
     * @param redirectUri where the answer goes. Only a server takes a form, and not an app
     */
    public static Optional<ResponseMode> find(@Nullable String text, String redirectUri) {
        return text == null
                ? Optional.of(QUERY)
                : EnumValue.find(ResponseMode.class, text)
                        .filter(mode -> mode != FORM_POST || redirectUri.startsWith("http"));
    }
}
