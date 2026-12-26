package org.janus.modules.scim.domain.resource;

import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("What another system says about a resource")
class ResourceReaderTest {

    private static Result<Map<String, Object>> read(Map<String, Object> given) {
        return ResourceReader.read(given, ResourceType.USER.getSchema());
    }

    @Test
    @DisplayName("gets the names of the schema, whatever their capital letters were")
    void names() {
        assertThat(read(Map.of("USERNAME", "ana", "Name", Map.of("GivenName", "Ana"))).getData())
                .isEqualTo(Map.of("userName", "ana", "name", Map.of("givenName", "Ana")));
    }

    @Test
    @DisplayName("loses what Janus does not know and what only Janus decides")
    void unknown() {
        assertThat(read(Map.of(
                "schemas", List.of("urn:user"), "id", "1", "meta", Map.of("created", "x"), "nickName", "a",
                "groups", List.of(Map.of("value", "1")), "userName", "ana",
                "name", Map.of("honorificPrefix", "Dr."))).getData())
                .isEqualTo(Map.of("userName", "ana"));
    }

    @Test
    @DisplayName("counts as nothing when it is null or empty")
    void nothing() {
        Map<String, Object> given = new HashMap<>();
        given.put("externalId", null);
        given.put("emails", List.of());
        given.put("name", null);

        assertThat(read(given).getData()).isEmpty();
    }

    @Test
    @DisplayName("has booleans that somebody wrote as a text")
    void booleans() {
        assertThat(read(Map.of("active", "True", "emails", Map.of("value", "a@x.org", "primary", "true"))).getData())
                .isEqualTo(Map.of("active", true, "emails", List.of(Map.of("value", "a@x.org", "primary", true))));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"userName", "active", "name", "emails"})
    @DisplayName("is refused when a value is of another type: ")
    void wrongType(String attribute) {
        assertThat(read(Map.of(attribute, 5)))
                .returns(400, Result::getStatus)
                .returns("invalidValue", Result::getCode);
    }

    @Test
    @DisplayName("is refused when one of many values is wrong")
    void oneOfMany() {
        assertThat(read(Map.of("emails", List.of(Map.of("value", "a@x.org"), "b@x.org"))))
                .returns("invalidValue", Result::getCode);
    }
}
