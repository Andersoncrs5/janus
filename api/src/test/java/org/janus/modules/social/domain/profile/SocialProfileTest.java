package org.janus.modules.social.domain.profile;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("SocialProfile")
class SocialProfileTest {

    static Stream<Arguments> labels() {
        return Stream.of(
                argumentSet("the e-mail",
                        new SocialProfile("x", "7", "ana@example.org", true, "Ana"), "ana@example.org"),
                argumentSet("the name without an e-mail", new SocialProfile("x", "7", null, false, "Ana"), "Ana"),
                argumentSet("the id when there is nothing else", new SocialProfile("x", "7", null, false, null), "7"));
    }

    @ParameterizedTest
    @MethodSource("labels")
    @DisplayName("is known to its owner by ")
    void label(SocialProfile profile, String expected) {
        assertThat(profile.label()).isEqualTo(expected);
    }

    @Test
    @DisplayName("has nothing in place of an empty text, and no text that the database would not take")
    void cleans() {
        SocialProfile profile = new SocialProfile("x", "7", " ", false, " " + "a".repeat(200) + " ");

        assertThat(profile.email()).isNull();
        assertThat(profile.name()).isEqualTo("a".repeat(150));
        assertThatThrownBy(() -> new SocialProfile("x", " ", null, false, null))
                .isInstanceOfSatisfying(ProviderException.class,
                        problem -> assertThat(problem.getKind()).isEqualTo(ProviderException.Kind.REFUSED));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ana", "ana@", "@example.org", "ana souza@example.org", "a@b@c"})
    @DisplayName("has no e-mail when it is something else: ")
    void notAnEmail(String text) {
        assertThat(new SocialProfile("x", "7", text, true, null).email()).isNull();
        assertThat(new SocialProfile("x", "7", "a".repeat(310) + "@example.org", true, null).email()).isNull();
    }

    @Test
    @DisplayName("has the e-mail that the provider verified, however long the database takes it")
    void verified() {
        String longest = "a".repeat(320 - "@example.org".length()) + "@example.org";

        assertThat(new SocialProfile("x", "7", longest, true, null)).returns(longest, SocialProfile::email)
                .returns(true, SocialProfile::emailVerified);
        assertThat(new SocialProfile("x", "7", longest, false, null).emailVerified()).isFalse();
    }

    @Test
    @DisplayName("without an e-mail has none that is verified")
    void nothingToVerify() {
        assertThat(new SocialProfile("x", "7", null, true, null).emailVerified()).isFalse();
    }
}
