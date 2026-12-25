package org.janus.shared.infrastructure.security;

import org.janus.support.TestKeys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("HmacSignatureAdapter")
class HmacSignatureAdapterTest {

    private final HmacSignatureAdapter signer = new HmacSignatureAdapter(TestKeys.of('a'));

    @Test
    @DisplayName("knows what it signed")
    void knowsItsOwn() {
        String signature = signer.sign("Ana opened the door", "door");

        assertThat(signer.isRight(signature, "Ana opened the door", "door")).isTrue();
        assertThat(signature).doesNotContain("Ana").hasSizeLessThan(60);
    }

    @Test
    @DisplayName("does not take the signature of another text, or of the same text for another purpose")
    void otherText() {
        String signature = signer.sign("Ana opened the door", "door");

        assertThat(signer.isRight(signature, "Bia opened the door", "door")).isFalse();
        assertThat(signer.isRight(signature, "Ana opened the door", "window")).isFalse();
        assertThat(signer.isRight(signer.sign("b", "a"), "", "a\nb")).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "garbage", "unknown.AAAA", ".", "a.b.c"})
    @DisplayName("does not take what is no signature")
    void garbage(String signature) {
        assertThat(signer.isRight(signature, "Ana opened the door", "door")).isFalse();
    }

    @Test
    @DisplayName("still knows what it signed with a previous key, and nothing that somebody signs with another one")
    void previousKeys() {
        String old = new HmacSignatureAdapter(TestKeys.of('b')).sign("Ana opened the door", "door");

        assertThat(new HmacSignatureAdapter(TestKeys.of('a', 'b')).isRight(old, "Ana opened the door", "door")).isTrue();
        assertThat(signer.isRight(old, "Ana opened the door", "door")).isFalse();
    }

    @Test
    @DisplayName("signs the same way forever, because the signatures of today are checked in years")
    void neverChanges() {
        assertThat(signer.sign("Ana opened the door", "door")).isEqualTo("BZpIlr3t.jL58eDh6QjhnOJeppl9Q9CocqOOLyM8KNOgHrzJ_Sj0");
    }
}
