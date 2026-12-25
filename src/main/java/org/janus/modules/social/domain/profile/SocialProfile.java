package org.janus.modules.social.domain.profile;

import jakarta.annotation.Nullable;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * What a provider, which is another system where people log in, says about who just logged in there.
 *
 * @param provider      which one, such as {@code google}
 * @param subject       how it calls the person. It never changes, unlike the e-mail
 * @param email         {@code null} when it does not say
 * @param emailVerified whether it made sure that the e-mail is of the person
 * @param name          the full name, {@code null} when it does not say
 */
public record SocialProfile(
        String provider,
        String subject,
        @Nullable String email,
        boolean emailVerified,
        @Nullable String name
) {

    private static final int MAX_NAME = 150;

    public SocialProfile {
        subject = clean(subject);
        if (subject == null) {
            throw new IllegalArgumentException(provider + " did not say who the person is");
        }
        email = clean(email);
        emailVerified = emailVerified && email != null;
        name = clean(name);
        if (name != null && name.length() > MAX_NAME) {
            name = name.substring(0, MAX_NAME);
        }
    }

    @Nullable
    private static String clean(@Nullable String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    /**
     * @return what the person knows this account by, among others that they have there
     */
    public String label() {
        return Stream.of(email, name).filter(Objects::nonNull).findFirst().orElse(subject);
    }
}
