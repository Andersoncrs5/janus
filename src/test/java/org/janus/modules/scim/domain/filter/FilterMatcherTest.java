package org.janus.modules.scim.domain.filter;

import org.janus.modules.scim.domain.schema.ResourceType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Values that a filter looks for")
class FilterMatcherTest {

    private static final Map<String, Object> WORK =
            Map.of("value", "Ana@Example.com", "type", "work", "primary", true);

    private static boolean matches(String filter, Map<String, Object> value) {
        Filter parsed = FilterParser.parsePath("emails[" + filter + "]", ResourceType.USER.getSchema())
                .getData().filter();
        return FilterMatcher.matches(parsed, value);
    }

    @ParameterizedTest(name = "{0} is {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '\'', textBlock = """
            type eq "WORK"                             | true
            type eq "home"                             | false
            type ne "home"                             | true
            type ne "work"                             | false
            value co "@example"                        | true
            value sw "ana"                             | true
            value sw "bea"                             | false
            value ew ".COM"                            | true
            value ew ".org"                            | false
            primary eq true                            | true
            primary eq false                           | false
            primary pr                                 | true
            type eq "work" and primary eq false        | false
            type eq "work" and primary eq true         | true
            type eq "home" or primary eq true          | true
            type eq "home" or primary eq false         | false
            not (type eq "home")                       | true
            value gt "ama"                             | true
            value ge "ana@example.com"                 | true
            value lt "ana@example.com"                 | false
            value le "ana@example.com"                 | true
            """)
    @DisplayName("are found without looking at capital letters: ")
    void matching(String filter, boolean found) {
        assertThat(matches(filter, WORK)).isEqualTo(found);
    }

    @Test
    @DisplayName("are not there when a part is missing, which is different from everything")
    void missingPart() {
        Map<String, Object> bare = Map.of("value", "ana@example.com");

        assertThat(matches("type eq \"work\"", bare)).isFalse();
        assertThat(matches("type ne \"work\"", bare)).isTrue();
        assertThat(matches("type pr", bare)).isFalse();
        assertThat(matches("type eq null", bare)).isTrue();
    }

    @Test
    @DisplayName("count with their capital letters where these make a difference")
    void caseExact() {
        Filter filter = FilterParser.parsePath("members[value eq \"ABC\"]", ResourceType.GROUP.getSchema())
                .getData().filter();

        assertThat(FilterMatcher.matches(filter, Map.of("value", "ABC"))).isTrue();
        assertThat(FilterMatcher.matches(filter, Map.of("value", "abc"))).isFalse();
    }
}
