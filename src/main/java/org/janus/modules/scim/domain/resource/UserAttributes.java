package org.janus.modules.scim.domain.resource;

import jakarta.annotation.Nullable;
import org.janus.shared.domain.result.Result;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import static java.util.stream.Collectors.collectingAndThen;
import static java.util.stream.Collectors.joining;

/**
 * A user of Janus in the words of the protocol, and the other way around.
 */
public final class UserAttributes {

    /**
     * There is one address, and the companies that send it call it this.
     */
    private static final String KIND = "work";

    private UserAttributes() {
    }

    public static Map<String, Object> of(ProvisionedUser user) {
        UserProfile profile = user.profile();
        Map<String, Object> name = new LinkedHashMap<>();
        put(name, "formatted", profile.fullName());
        put(name, "givenName", profile.givenName());
        put(name, "familyName", profile.familyName());

        Map<String, Object> attributes = new LinkedHashMap<>();
        put(attributes, "externalId", profile.externalId());
        put(attributes, "userName", profile.userName());
        put(attributes, "name", name.isEmpty() ? null : name);
        put(attributes, "displayName", profile.fullName());
        put(attributes, "active", profile.active());
        put(attributes, "emails", List.of(Map.of("value", profile.email(), "type", KIND, "primary", true)));
        if (!user.groups().isEmpty()) {
            attributes.put("groups", user.groups().stream()
                    .map(group -> Map.of("value", group.id().toString(), "display", group.name())).toList());
        }
        return attributes;
    }

    private static void put(Map<String, Object> attributes, String name, @Nullable Object value) {
        if (value != null) {
            attributes.put(name, value);
        }
    }

    /**
     * @param given  in the words of the schema
     * @param before {@code null} for a user who is not here yet
     */
    public static Result<UserProfile> read(Map<String, Object> given, @Nullable UserProfile before) {
        String userName = text(given, "userName");
        if (userName == null) {
            return ScimProblem.INVALID_VALUE.because("A user needs a userName");
        }
        String email = emailIn(given, userName, before);
        if (email == null) {
            return ScimProblem.INVALID_VALUE.because(
                    "A user needs an e-mail: one in 'emails', or a userName that is one");
        }
        Map<String, Object> name = partsOf(given.get("name"));
        return Result.ok(UserProfile.builder()
                .userName(userName)
                .email(email)
                .externalId(text(given, "externalId"))
                .fullName(fullNameIn(given, name, before))
                .givenName(text(name, "givenName"))
                .familyName(text(name, "familyName"))
                .active(given.get("active") instanceof Boolean active ? active : before == null || before.active())
                .build());
    }

    private static @Nullable String text(Map<String, Object> values, String name) {
        return values.get(name) instanceof String text && !text.isBlank() ? text.strip() : null;
    }

    /**
     * Many systems call a user by the e-mail, and only change the name of the two when it is another one.
     */
    private static @Nullable String emailIn(
            Map<String, Object> given, String userName, @Nullable UserProfile before) {
        String email = primaryIn(given);
        boolean isNew = email != null && (before == null || !email.equalsIgnoreCase(before.email()));
        if (isNew) {
            return email;
        }
        boolean isAddress = userName.indexOf('@') > 0;
        if (before == null) {
            return isAddress ? userName : null;
        }
        return isAddress && before.isNamedByEmail() ? userName : before.email();
    }

    private static @Nullable String primaryIn(Map<String, Object> given) {
        List<Map<String, Object>> emails = given.get("emails") instanceof List<?> several
                ? several.stream().map(UserAttributes::partsOf).filter(email -> text(email, "value") != null).toList()
                : List.of();
        return emails.stream()
                .filter(email -> Boolean.TRUE.equals(email.get("primary")))
                .findFirst()
                .or(() -> emails.stream().findFirst())
                .map(email -> text(email, "value"))
                .orElse(null);
    }

    /**
     * There are three ways to say the same, and a system may change only one of them. That one counts.
     */
    private static @Nullable String fullNameIn(
            Map<String, Object> given, Map<String, Object> name, @Nullable UserProfile before) {
        String parts = Stream.of("givenName", "familyName")
                .map(part -> text(name, part))
                .filter(Objects::nonNull)
                .collect(collectingAndThen(joining(" "), joined -> joined.isEmpty() ? null : joined));
        Stream<String> written = Stream.of(text(given, "displayName"), text(name, "formatted"))
                .filter(Objects::nonNull);
        if (before == null) {
            return written.findFirst().orElse(parts);
        }
        return written.filter(full -> !full.equals(before.fullName())).findFirst()
                .orElseGet(() -> parts == null || isSameName(name, before) ? before.fullName() : parts);
    }

    private static boolean isSameName(Map<String, Object> name, UserProfile before) {
        return Objects.equals(text(name, "givenName"), before.givenName())
                && Objects.equals(text(name, "familyName"), before.familyName());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> partsOf(@Nullable Object value) {
        return value instanceof Map<?, ?> parts ? (Map<String, Object>) parts : Map.of();
    }
}
