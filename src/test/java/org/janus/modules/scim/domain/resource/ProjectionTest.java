package org.janus.modules.scim.domain.resource;

import jakarta.annotation.Nullable;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("What of a resource somebody sees")
class ProjectionTest {

    private static final Map<String, Object> ANA = Map.of(
            "schemas", List.of("urn:user"),
            "id", "42",
            "userName", "ana",
            "name", Map.of("givenName", "Ana", "familyName", "Silva"),
            "emails", List.of(Map.of("value", "ana@example.com", "type", "work")));

    private static Map<String, Object> see(@Nullable String attributes, @Nullable String excluded) {
        return Projection.of(attributes, excluded, ResourceType.USER.getSchema()).of(ANA);
    }

    @Test
    @DisplayName("is everything when nobody says anything")
    void everything() {
        assertThat(see(null, null)).isEqualTo(ANA);
        assertThat(see("", " ")).isEqualTo(ANA);
    }

    @Test
    @DisplayName("is what they want, always with the id")
    void wanted() {
        assertThat(see("userName, NAME", null)).containsOnlyKeys("schemas", "id", "userName", "name");
        assertThat(see("urn:ietf:params:scim:schemas:core:2.0:User:userName", null))
                .containsOnlyKeys("schemas", "id", "userName");
        assertThat(see("nickName", null)).containsOnlyKeys("schemas", "id");
    }

    @Test
    @DisplayName("is only a part of something")
    void parts() {
        assertThat(see("name.givenName,emails.value", null))
                .containsEntry("name", Map.of("givenName", "Ana"))
                .containsEntry("emails", List.of(Map.of("value", "ana@example.com")))
                .doesNotContainKey("userName");
        assertThat(see("name,name.givenName", null)).containsEntry("name", ANA.get("name"));
    }

    @Test
    @DisplayName("is all but what they do not want, always with the id")
    void unwanted() {
        assertThat(see(null, "emails,id,schemas,name.givenName"))
                .containsOnlyKeys("schemas", "id", "userName", "name")
                .containsEntry("name", Map.of("familyName", "Silva"));
    }

    @Test
    @DisplayName("tells who looks for the values whether they are needed")
    void includes() {
        Projection projection = Projection.of("members.value", null, ResourceType.GROUP.getSchema());

        assertThat(projection.includes("members")).isTrue();
        assertThat(projection.includes("displayName")).isFalse();
        assertThat(projection.includes("id")).isTrue();
    }
}
