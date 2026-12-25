package org.janus.architecture;

import io.quarkus.arc.All;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@Tag("architecture")
@DisplayName("The guide of the personal data")
class PersonalDataGuideTest {

    private static final Pattern ROW = Pattern.compile("(?m)^\\| `([a-z_]+)`\\s+\\| (?:`(\\w+)`)?\\s*\\| (\\w+)");

    @Inject
    @All
    List<HasPersonalData> repositories;

    @Test
    @DisplayName("says what becomes of each table that has something about a user")
    void tables() throws IOException {
        List<String> told = ROW.matcher(Files.readString(Path.of("docs/PERSONAL_DATA.md"))).results()
                .map(PersonalDataGuideTest::describe).toList();

        assertThat(told).containsExactlyInAnyOrderElementsOf(repositories.stream()
                .map(HasPersonalData::personalData).map(PersonalDataGuideTest::describe).toList());
    }

    private static String describe(MatchResult row) {
        return "%s, %s in a copy: %s".formatted(row.group(1), row.group(2), row.group(3));
    }

    private static String describe(PersonalData data) {
        return "%s, %s in a copy: %s".formatted(data.table(), data.copied().isEmpty() ? null : data.name(),
                data.stays() ? "Stays" : data.change() == null ? "Goes" : "Changes");
    }
}
