package org.janus.modules.scim.domain.filter;

import jakarta.annotation.Nullable;
import org.janus.modules.scim.domain.schema.Attribute;
import org.janus.modules.scim.domain.schema.AttributePath;
import org.janus.modules.scim.domain.schema.ResourceSchema;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.OffsetDateTime;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Filters of SCIM")
class FilterParserTest {

    private static final ResourceSchema USER = ResourceType.USER.getSchema();

    private static Filter parse(String text) {
        Result<Filter> result = FilterParser.parse(text, USER);
        assertThat(result.isSuccess()).as(result.getError()).isTrue();
        return result.getData();
    }

    /**
     * @return the filter with all of its parentheses, so that a test sees what belongs together
     */
    private static String shapeOf(Filter filter) {
        return switch (filter) {
            case Filter.And(Filter left, Filter right) -> "(" + shapeOf(left) + " and " + shapeOf(right) + ")";
            case Filter.Or(Filter left, Filter right) -> "(" + shapeOf(left) + " or " + shapeOf(right) + ")";
            case Filter.Not(Filter inner) -> "not" + shapeOf(inner);
            case Filter.Any(Attribute attribute, Filter inner) -> attribute.name() + "[" + shapeOf(inner) + "]";
            case Filter.Present(AttributePath path) -> "(" + path.name() + " pr)";
            case Filter.Comparison(AttributePath path, Operator operator, Object value) ->
                    "(" + path.name() + " " + operator.getValue() + " " + value + ")";
        };
    }

    @Nested
    @DisplayName("understand")
    class Understands {

        @ParameterizedTest(name = "{0} as {1}")
        @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
                userName eq "ana@example.com"                 | (userName eq ana@example.com)
                USERNAME EQ "ana"                             | (userName eq ana)
                name.familyName co "O'Malley"                 | (name.familyName co O'Malley)
                urn:ietf:params:scim:schemas:core:2.0:User:userName sw "J" | (userName sw J)
                active eq true                                | (active eq true)
                active eq "False"                             | (active eq false)
                displayName pr                                | (displayName pr)
                meta.lastModified gt "2011-05-13T04:42:34Z"   | (meta.lastModified gt 2011-05-13T04:42:34Z)
                emails eq "ana@example.com"                   | (emails.value eq ana@example.com)
                externalId eq null                            | not(externalId pr)
                externalId ne null                            | (externalId pr)
                emails[type eq "work" and value co "@example.com"] | emails[((type eq work) and (value co @example.com))]
                id eq "a" and active eq true or active eq false | (((id eq a) and (active eq true)) or (active eq false))
                id eq "a" or active eq true and active eq false | ((id eq a) or ((active eq true) and (active eq false)))
                (id eq "a" or active eq true) and active eq false | (((id eq a) or (active eq true)) and (active eq false))
                not (userName eq "a") and active eq true      | (not(userName eq a) and (active eq true))
                """)
        @DisplayName("the filters of the RFC: ")
        void grammar(String text, String shape) {
            assertThat(shapeOf(parse(text))).isEqualTo(shape);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
                "a\\"b"       | a"b
                "a\\\\b"      | a\\b
                "\\u00e9t\\u00E9" | été
                "a) or (b"    | a) or (b
                "a\\/b"       | a/b
                """)
        @DisplayName("what is between quotes as it is in JSON")
        void escapes(String quoted, String meaning) {
            assertThat(parse("userName eq " + quoted))
                    .isInstanceOfSatisfying(Filter.Comparison.class, one -> assertThat(one.value()).isEqualTo(meaning));
        }

        @Test
        @DisplayName("a moment with the hours of another place")
        void moment() {
            assertThat(parse("meta.created ge \"2026-01-01T00:00:00-03:00\""))
                    .isInstanceOfSatisfying(Filter.Comparison.class, one -> assertThat(one.value())
                            .isEqualTo(OffsetDateTime.parse("2026-01-01T00:00:00-03:00")));
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(Operator.class)
        @DisplayName("every operator with a text")
        void operators(Operator operator) {
            assertThat(shapeOf(parse("userName " + operator.getValue() + " \"a\"")))
                    .isEqualTo("(userName " + operator.getValue() + " a)");
        }
    }

    @Nested
    @DisplayName("refuse")
    class Refuses {

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
                ``                              | There should be an attribute at the end
                userName                        | There should be an operator at the end
                userName eq                     | There should be a value at the end
                userName eq ana                 | There should be a value where 'ana' is
                userName eq 1e99999999999       | There should be a value where '1e99999999999' is
                userName is "a"                 | 'is' is not an operator
                nickName eq "a"                 | There is no attribute 'nickName' to look for
                name.middleName eq "a"          | There is no attribute 'name.middleName' to look for
                name.givenName.first eq "a"     | There is no attribute 'name.givenName.first' to look for
                name eq "Ana"                   | 'name' has several parts. Say which one, as in name.formatted
                password sw "a"                 | Nobody can look for 'password'
                password pr                     | Nobody can look for 'password'
                active gt true                  | 'gt' makes no sense for 'active'
                active co "r"                   | 'co' makes no sense for 'active'
                meta.created sw "2026"          | 'sw' makes no sense for 'meta.created'
                meta.created gt "yesterday"     | 'yesterday' is not a value of 'meta.created'
                active eq "maybe"               | 'maybe' is not a value of 'active'
                userName eq 5                   | There should be a value where '5' is
                userName gt null                | null has no order and no letters
                (userName eq "a"                | There should be ')' at the end
                userName eq "a" userName eq "b" | There should be the end, 'and' or 'or' where 'userName' is
                userName eq "a" and             | There should be an attribute at the end
                userName eq "a                  | Nobody understands what is at the character 13
                userName eq 'a'                 | Nobody understands what is at the character 13
                userName eq "a"; DROP TABLE     | Nobody understands what is at the character 16
                userName[value eq "a"]          | 'userName' has no parts to look into
                emails[type eq "work"           | There should be ']' at the end
                emails[userName eq "a"]         | There is no attribute 'userName' to look for
                """)
        @DisplayName("what is no filter, and say why: ")
        void explains(String text, String reason) {
            assertThat(FilterParser.parse(text, USER))
                    .returns(400, Result::getStatus)
                    .returns("invalidFilter", Result::getCode)
                    .returns(reason, Result::getError);
        }

        @Test
        @DisplayName("more parentheses than anybody needs")
        void depth() {
            assertThat(parse("(".repeat(19) + "active eq true" + ")".repeat(19))).isNotNull();
            assertThat(FilterParser.parse("(".repeat(20) + "active eq true" + ")".repeat(20), USER))
                    .returns("It has too many parentheses", Result::getError);
            assertThat(parse(String.join(" or ", Collections.nCopies(30, "(active eq true)")))).isNotNull();
        }

        @Test
        @DisplayName("a text that is too long, before looking at it")
        void length() {
            assertThat(parse("userName eq \"" + "a".repeat(4000 - 14) + "\"")).isNotNull();
            assertThat(FilterParser.parse("userName eq \"" + "a".repeat(4000 - 13) + "\"", USER))
                    .returns("invalidFilter", Result::getCode)
                    .returns("It is longer than 4000 characters", Result::getError);
        }

        @Test
        @Timeout(2)
        @DisplayName("quickly what looks like a text for a long time")
        void noBacktracking() {
            assertThat(FilterParser.parse("userName eq \"" + "\\a".repeat(1900), USER).isFailure()).isTrue();
        }
    }

    @Nested
    @DisplayName("as paths")
    class Paths {

        private static Target pathOf(String text) {
            Result<Target> result = FilterParser.parsePath(text, USER);
            assertThat(result.isSuccess()).as(result.getError()).isTrue();
            return result.getData();
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
                userName                         | userName        |
                NAME.givenname                   | name.givenName  |
                emails                           | emails          |
                emails[type eq "work"]           | emails          | (type eq work)
                emails[type eq "work"].value     | emails.value    | (type eq work)
                emails[primary eq true].VALUE    | emails.value    | (primary eq true)
                """)
        @DisplayName("say what to change: ")
        void targets(String text, String name, @Nullable String filter) {
            Target target = pathOf(text);

            assertThat(target.path().name()).isEqualTo(name);
            assertThat(target.filter() == null ? null : shapeOf(target.filter())).isEqualTo(filter);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {
                "nickName", "name.middleName", "emails[type eq \"work\"].display", "addresses[type eq \"work\"].country",
                "urn:ietf:params:scim:schemas:extension:enterprise:2.0:User:department"})
        @DisplayName("are about nothing when Janus does not know what they say")
        void unknown(String text) {
            assertThat(pathOf(text)).isEqualTo(new Target(null, null));
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {
                "", "emails[type eq \"work\"", "emails[type]", "emails[type eq \"work\"]value", "userName eq \"a\"",
                "[type eq \"work\"]", "\"userName\""})
        @DisplayName("have to be written well")
        void malformed(String text) {
            assertThat(FilterParser.parsePath(text, USER))
                    .returns(400, Result::getStatus)
                    .returns("invalidPath", Result::getCode);
        }
    }
}
