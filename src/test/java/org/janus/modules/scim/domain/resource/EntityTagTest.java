package org.janus.modules.scim.domain.resource;

import jakarta.annotation.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Version of a resource")
class EntityTagTest {

    @ParameterizedTest(name = "{0} is {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '\'', nullValues = "none", textBlock = """
            none               | true
            *                  | true
            W/"7"              | true
            "7"                | true
            W/"6"              | false
            W/"6", W/"7"       | true
            W/"6", W/"8"       | false
            7                  | false
            ''                 | false
            """)
    @DisplayName("is the seventh with the tag ")
    void matching(@Nullable String header, boolean matches) {
        assertThat(EntityTag.of(7)).isEqualTo("W/\"7\"");
        assertThat(EntityTag.matches(header, 7)).isEqualTo(matches);
    }
}
