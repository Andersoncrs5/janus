package org.janus.modules.social.adapter.out.provider;

import jakarta.annotation.Nullable;
import org.janus.modules.social.domain.profile.ProviderException;

import java.util.Map;

import static org.janus.modules.social.domain.profile.ProviderException.Kind.REFUSED;

/**
 * Reads the fields of what a provider says, which may have any type.
 */
final class Answers {

    private Answers() {
    }

    /**
     * @return {@code null} when it is not there, is empty or is not a text or a number
     */
    @Nullable
    static String text(Map<String, ?> answer, String field) {
        return switch (answer.get(field)) {
            case String text when !text.isBlank() -> text.strip();
            case Integer number -> number.toString();
            case Long number -> number.toString();
            case null, default -> null;
        };
    }

    /**
     * @param missing what to say when it is not there
     */
    static String required(Map<String, ?> answer, String field, String missing) {
        String text = text(answer, field);
        if (text == null) {
            throw new ProviderException(REFUSED, missing, null);
        }
        return text;
    }

    /**
     * @return the code of RFC 6749, for the end of a message. The descriptions may have anything, so they stay out
     */
    static String error(Map<?, ?> answer) {
        return answer.get("error") instanceof String code && code.matches("[\\w.-]{1,60}") ? " and " + code : "";
    }

    /**
     * Some providers write it as a text.
     */
    static boolean isTrue(Map<String, ?> answer, String field) {
        Object value = answer.get(field);
        return Boolean.TRUE.equals(value) || "true".equals(value);
    }
}
