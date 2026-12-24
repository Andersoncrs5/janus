package org.janus.modules.identity.application.service.credential;

import com.nulabinc.zxcvbn.Feedback;
import com.nulabinc.zxcvbn.Strength;
import com.nulabinc.zxcvbn.Zxcvbn;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.PasswordProperties;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Refuses passwords that are easy to guess. It measures how hard that is instead of asking for some kinds of
 * characters, which people answer with "Password1!".
 */
@ApplicationScoped
@RequiredArgsConstructor
public class PasswordPolicy {

    private static final String APPLICATION = "janus";
    private static final Pattern WORDS = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final int MIN_NAME = 3;

    private final PasswordProperties properties;
    private final Zxcvbn zxcvbn = new Zxcvbn();

    public Result<Void> check(String password, UserEntity user) {
        int length = password.codePointCount(0, password.length());
        if (length < properties.minLength()) {
            return weak("must have at least " + properties.minLength() + " characters");
        }
        if (length > properties.maxLength()) {
            return weak("must have at most " + properties.maxLength() + " characters");
        }
        String rest = withoutNames(password, user);
        Strength strength = zxcvbn.measure(rest);
        if (strength.getScore() >= properties.minStrength()) {
            return Result.ok();
        }
        String names = rest.equals(password) ? "" : "Your name and your e-mail do not count. ";
        return weak("is easy to guess. " + names + adviceOf(strength.getFeedback()));
    }

    /**
     * Who guesses tries the names of the user first, so they add nothing to a password.
     */
    private static String withoutNames(String password, UserEntity user) {
        String names = Stream.of(APPLICATION, user.getEmail(), user.getUsername(), user.getFullName())
                .filter(Objects::nonNull)
                .flatMap(name -> Stream.concat(Stream.of(name), WORDS.splitAsStream(name)))
                .filter(name -> name.length() >= MIN_NAME)
                .map(Pattern::quote)
                .collect(Collectors.joining("|"));
        return Pattern.compile(names, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(password).replaceAll("");
    }

    private static String adviceOf(Feedback feedback) {
        return Stream.concat(
                        Stream.of(feedback.getWarning(Locale.ENGLISH)),
                        feedback.getSuggestions(Locale.ENGLISH).stream())
                .filter(advice -> !advice.isEmpty())
                .collect(Collectors.joining(" "));
    }

    private static Result<Void> weak(String reason) {
        return Result.<Void>invalid("Choose another password", List.of(new FieldError("password", reason)))
                .withCode("weak_password");
    }
}
