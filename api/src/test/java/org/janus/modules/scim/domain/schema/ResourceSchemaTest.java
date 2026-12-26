package org.janus.modules.scim.domain.schema;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Schema of a resource")
class ResourceSchemaTest {

    private static final ResourceSchema USER = ResourceType.USER.getSchema();

    @ParameterizedTest(name = "{0} is {1}")
    @CsvSource({
            "username, userName",
            "ID, id",
            "externalid, externalId",
            "name.FAMILYNAME, name.familyName",
            "meta.lastModified, meta.lastModified",
            "URN:ietf:params:scim:schemas:core:2.0:user:name.givenName, name.givenName",
            "emails.value, emails.value",
            "groups.$ref, groups.$ref",
    })
    @DisplayName("knows its names whatever their capital letters are: ")
    void paths(String text, String name) {
        assertThat(USER.path(text)).get().returns(name, AttributePath::name);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "nickName", "name.middleName", "name.givenName.first", "userName.value", "", ".", "name.",
            "urn:ietf:params:scim:schemas:core:2.0:Group:displayName"})
    @DisplayName("knows no other names")
    void unknown(String text) {
        assertThat(USER.path(text)).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(ResourceType.class)
    @DisplayName("says what each attribute is for, and gives parts only to those that have some")
    void isComplete(ResourceType type) {
        assertThat(type.getSchema().attributes())
                .flatExtracting(attribute -> Stream.concat(Stream.of(attribute), attribute.parts().stream()).toList())
                .isNotEmpty()
                .allSatisfy(attribute -> {
                    assertThat(attribute.description()).isNotBlank();
                    assertThat(attribute.parts().isEmpty()).isNotEqualTo(attribute.isComplex());
                });
    }

    @Test
    @DisplayName("never gives a password back")
    void password() {
        assertThat(USER.attribute("password")).get()
                .returns(Mutability.WRITE_ONLY, Attribute::mutability)
                .returns(Returned.NEVER, Attribute::returned);
    }
}
