package org.janus.modules.scim.application.dto;

import org.janus.modules.scim.domain.resource.ResourceSearch;
import org.janus.modules.scim.domain.schema.ResourceSchema;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("ResourceSearchDTO")
class ResourceSearchDTOTest {

    private static final ResourceSchema USER = ResourceType.USER.getSchema();

    @Test
    @DisplayName("looks for the first hundred, in the order in which they came, when nobody says anything")
    void defaults() {
        assertThat(new ResourceSearchDTO().toSearch(USER).getData())
                .isEqualTo(new ResourceSearch(null, null, false, 1, 100));
    }

    @ParameterizedTest
    @CsvSource({"0, 0, 1, 0", "-5, -1, 1, 0", "3, 7, 3, 7", "1, 100000, 1, 200"})
    @DisplayName("takes the nearest number that makes sense: ")
    void numbers(int startIndex, int count, long first, int size) {
        assertThat(ResourceSearchDTO.builder().startIndex(startIndex).count(count).build().toSearch(USER).getData())
                .returns(first, ResourceSearch::startIndex).returns(size, ResourceSearch::count);
    }

    @ParameterizedTest
    @CsvSource({"username, userName", "name.familyName, name.familyName", "emails, emails.value", "meta.created, "
            + "meta.created"})
    @DisplayName("sorts by the attribute, or by the value of it: ")
    void sorts(String given, String path) {
        assertThat(ResourceSearchDTO.builder().sortBy(given).sortOrder("descending").build().toSearch(USER).getData())
                .returns(true, ResourceSearch::descending)
                .extracting(search -> search.sortBy().name()).isEqualTo(path);
    }

    @ParameterizedTest
    @ValueSource(strings = {"shoeSize", "password", "name", "name.first", "userName desc"})
    @DisplayName("does not sort by ")
    void unsortable(String attribute) {
        assertThat(ResourceSearchDTO.builder().sortBy(attribute).build().toSearch(USER))
                .returns("invalidPath", Result::getCode).extracting(Result::getError).asString().contains(attribute);
    }
}
