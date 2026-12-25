package org.janus.shared.domain.page;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Slice")
class SliceTest {

    @Test
    @DisplayName("says where the next ones start when one more was found than somebody wants")
    void moreLeft() {
        assertThat(Slice.of(List.of(9L, 8L, 6L), 2, id -> id)).isEqualTo(new Slice<>(List.of(9L, 8L), 8L));
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 4})
    @DisplayName("says when there is nothing more")
    void last(int size) {
        assertThat(Slice.of(List.of(9L, 8L, 6L), size, id -> id)).isEqualTo(new Slice<>(List.of(9L, 8L, 6L), null));
    }

    @Test
    @DisplayName("keeps its place when what it has becomes something else")
    void maps() {
        assertThat(new Slice<>(List.of(9L, 8L), 8L).map(id -> "record " + id))
                .isEqualTo(new Slice<>(List.of("record 9", "record 8"), 8L));
    }
}
