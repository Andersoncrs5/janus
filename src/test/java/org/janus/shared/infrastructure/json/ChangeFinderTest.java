package org.janus.shared.infrastructure.json;

import jakarta.annotation.Nullable;
import org.janus.shared.domain.event.FieldChange;
import org.janus.support.Snapshots;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("ChangeFinder")
class ChangeFinderTest {

    private static final OffsetDateTime EARLIER = OffsetDateTime.parse("2030-01-01T00:00:00Z");

    private final ChangeFinder changes = Snapshots.changeFinder();

    private record Door(String name, List<String> keys, @Nullable OffsetDateTime closesAt, OffsetDateTime updatedAt) {
    }

    private static Door door() {
        return new Door("Front", List.of("a", "b"), null, EARLIER);
    }

    @Test
    @DisplayName("says what each field was and what it is now")
    void changed() {
        Door after = new Door("Back", List.of("a"), EARLIER.plusDays(1), EARLIER.plusHours(1));

        assertThat(changes.between(door(), after)).containsExactly(
                new FieldChange("name", "Front", "Back"),
                new FieldChange("keys", List.of("a", "b"), List.of("a")),
                new FieldChange("closesAt", null, "2030-01-02T00:00:00Z"));
    }

    @Test
    @DisplayName("finds nothing when only the time of the change is another one")
    void same() {
        Door after = new Door("Front", List.of("a", "b"), null, EARLIER.plusHours(1));

        assertThat(changes.between(door(), after)).isEmpty();
    }
}
