package org.janus.modules.scim.domain.resource;

import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("A user in the words of the protocol")
class UserAttributesTest {

    private static final UserProfile ANA = UserProfile.builder().userName("ana@example.com").email("ana@example.com")
            .externalId("42").fullName("Ana Souza").givenName("Ana").familyName("Souza").active(true).build();

    private static Map<String, Object> attributesOf(UserProfile profile) {
        OffsetDateTime now = OffsetDateTime.now();
        return UserAttributes.of(new ProvisionedUser(UUID.randomUUID(), profile, List.of(), 0, now, now));
    }

    private static UserProfile read(UserProfile before, Map<String, Object> changes) {
        Map<String, Object> given = new HashMap<>(attributesOf(before));
        given.putAll(changes);
        return UserAttributes.read(given, before).getData();
    }

    @Test
    @DisplayName("is the same user again when nobody changes a word")
    void roundTrip() {
        assertThat(UserAttributes.read(attributesOf(ANA), null).getData()).isEqualTo(ANA);
        assertThat(UserAttributes.read(attributesOf(ANA), ANA).getData()).isEqualTo(ANA);
    }

    @Test
    @DisplayName("has its first and its last name")
    void parts() {
        assertThat(attributesOf(ANA))
                .containsEntry("name", Map.of("formatted", "Ana Souza", "givenName", "Ana", "familyName", "Souza"));
    }

    @Test
    @DisplayName("says nothing about what nobody knows")
    void unknown() {
        UserProfile bare = UserProfile.builder().userName("ana").email("ana@example.com").build();

        assertThat(attributesOf(bare)).containsOnlyKeys("userName", "active", "emails").containsEntry("active", false);
    }

    @Test
    @DisplayName("has the groups with their names")
    void groups() {
        UUID id = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now();
        ProvisionedUser user = new ProvisionedUser(UUID.randomUUID(), ANA,
                List.of(new ProvisionedUser.GroupOfUser(id, "Finance")), 0, now, now);

        assertThat(UserAttributes.of(user))
                .containsEntry("groups", List.of(Map.of("value", id.toString(), "display", "Finance")));
    }

    @Nested
    @DisplayName("has as e-mail")
    class Emails {

        @Test
        @DisplayName("the primary one, or the first one")
        void primary() {
            Map<String, Object> home = Map.of("value", "home@example.com", "type", "home");
            Map<String, Object> work = Map.of("value", "work@example.com", "primary", true);

            assertThat(UserAttributes.read(Map.of("userName", "ana", "emails", List.of(home, work)), null).getData())
                    .returns("work@example.com", UserProfile::email).returns("ana", UserProfile::userName);
            assertThat(UserAttributes.read(Map.of("userName", "ana", "emails", List.of(work, home)), null).getData())
                    .returns("work@example.com", UserProfile::email);
            assertThat(UserAttributes.read(Map.of("userName", "ana", "emails", List.of(home)), null).getData().email())
                    .isEqualTo("home@example.com");
        }

        @Test
        @DisplayName("the name, when it is an address and there is no other")
        void name() {
            assertThat(UserAttributes.read(Map.of("userName", "ana@example.com"), null).getData().email())
                    .isEqualTo("ana@example.com");
            assertThat(UserAttributes.read(Map.of("userName", "ana"), null)).returns("invalidValue", Result::getCode);
            assertThat(UserAttributes.read(Map.of("userName", "@ana"), null)).returns("invalidValue", Result::getCode);
            assertThat(UserAttributes.read(Map.of("userName", "ana", "emails", List.of(Map.of("type", "work"))), null))
                    .returns("invalidValue", Result::getCode);
        }

        @Test
        @DisplayName("the new name of a user who was called by the e-mail")
        void follows() {
            assertThat(read(ANA, Map.of("userName", "lima@example.com")).email()).isEqualTo("lima@example.com");
            assertThat(read(ANA, Map.of("userName", "ana")).email()).isEqualTo("ana@example.com");
            assertThat(read(ANA.toBuilder().userName("ana").build(), Map.of("userName", "lima@example.com")).email())
                    .isEqualTo("ana@example.com");
        }

        @Test
        @DisplayName("the new address, whatever the name is")
        void changes() {
            assertThat(read(ANA, Map.of("emails", List.of(Map.of("value", "lima@example.com")))))
                    .returns("lima@example.com", UserProfile::email).returns("ana@example.com", UserProfile::userName);
        }
    }

    @Nested
    @DisplayName("is called")
    class Names {

        @ParameterizedTest
        @CsvSource(nullValues = "-", value = {
                "Ana S., Ana Souza, Ana, Souza, Ana S.",
                "-,      Ana Souza, Ana, S,     Ana Souza",
                "-,      -,         Ana, Souza, Ana Souza",
                "-,      -,         -,   Souza, Souza",
                "-,      -,         -,   -,     -",
        })
        @DisplayName("by the first of these that a new user has: ")
        void created(String display, String formatted, String given, String family, String expected) {
            Map<String, Object> name = new HashMap<>();
            Map<String, Object> user = new HashMap<>(Map.of("userName", "ana@example.com", "name", name));
            Map.of("formatted", Optional.ofNullable(formatted), "givenName", Optional.ofNullable(given),
                    "familyName", Optional.ofNullable(family)).forEach((part, text) ->
                    text.ifPresent(value -> name.put(part, value)));
            Optional.ofNullable(display).ifPresent(value -> user.put("displayName", value));

            assertThat(UserAttributes.read(user, null).getData().fullName()).isEqualTo(expected);
        }

        @Test
        @DisplayName("by the one of them that is different from before")
        void changed() {
            Map<String, Object> name = Map.of("formatted", "Ana Souza", "givenName", "Ana", "familyName", "Lima");

            assertThat(read(ANA, Map.of("displayName", "Bia")).fullName()).isEqualTo("Bia");
            assertThat(read(ANA, Map.of("name", name))).returns("Ana Lima", UserProfile::fullName)
                    .returns("Lima", UserProfile::familyName);
            assertThat(read(ANA, Map.of("name", Map.of("formatted", "Bia", "givenName", "Ana", "familyName", "Souza")))
                    .fullName()).isEqualTo("Bia");
        }

        @Test
        @DisplayName("as before when the other system says nothing about it")
        void kept() {
            assertThat(UserAttributes.read(Map.of("userName", "ana@example.com"), ANA).getData())
                    .returns("Ana Souza", UserProfile::fullName).returns(null, UserProfile::givenName)
                    .returns(null, UserProfile::externalId).returns(true, UserProfile::active);
        }
    }

    @Test
    @DisplayName("may log in from the beginning, unless the other system says something else")
    void active() {
        UserProfile gone = ANA.toBuilder().active(false).build();

        assertThat(UserAttributes.read(Map.of("userName", "ana@example.com"), null).getData().active()).isTrue();
        assertThat(UserAttributes.read(Map.of("userName", "ana@example.com"), gone).getData().active()).isFalse();
        assertThat(read(gone, Map.of("active", true)).active()).isTrue();
    }

    @Test
    @DisplayName("needs a name")
    void needsName() {
        assertThat(UserAttributes.read(Map.of("userName", "  "), null))
                .returns("invalidValue", Result::getCode).extracting(Result::getError).asString().contains("userName");
    }
}
