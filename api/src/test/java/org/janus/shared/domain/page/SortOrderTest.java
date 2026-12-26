package org.janus.shared.domain.page;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

@Tag("unit")
@DisplayName("SortOrder")
class SortOrderTest {

    @Getter
    @RequiredArgsConstructor
    private enum BookColumn implements SortColumn {
        ID("id"),
        FULL_TITLE("fullTitle"),
        VERSION("version"),
        CREATED_AT("createdAt");

        private final String value;
    }

    private static List<String> sql(String... texts) {
        return SortOrder.parse(List.of(texts), BookColumn.CREATED_AT).stream().map(SortOrder::toSql).toList();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @DisplayName("is the one of the list when nobody says it")
    void byDefault(List<String> texts) {
        assertThat(SortOrder.parse(texts, BookColumn.CREATED_AT))
                .containsExactly(new SortOrder(BookColumn.CREATED_AT, true));
    }

    @Test
    @DisplayName("is the one of the list when somebody says nothing")
    void blank() {
        assertThat(sql("", " , ")).containsExactly("created_at DESC NULLS LAST");
    }

    @Test
    @DisplayName("has as many columns as somebody wants, in that order")
    void manyColumns() {
        assertThat(sql("id,fullTitle, version ,createdAt"))
                .containsExactly("id ASC", "full_title ASC", "version ASC", "created_at DESC NULLS LAST");
        assertThat(sql("version", "id")).as("the parameter may come again").containsExactly("version ASC", "id ASC");
    }

    @ParameterizedTest
    @CsvSource({
            "createdAt, created_at DESC NULLS LAST",
            "createdAt:asc, created_at ASC",
            "fullTitle:desc, full_title DESC NULLS LAST",
            "FULLTITLE : DESC, full_title DESC NULLS LAST"})
    @DisplayName("goes the other way when somebody says it")
    void direction(String text, String expected) {
        assertThat(sql(text)).containsExactly(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"password", "full_title", "id;DROP TABLE users", "id desc", "created_at DESC, id"})
    @DisplayName("is only by a column that the list has")
    void unknownColumn(String text) {
        assertThatIllegalArgumentException().isThrownBy(() -> sql(text))
                .withMessageStartingWith("'" + text.split(",")[0] + "'")
                .withMessageEndingWith("is not one of id, fullTitle, version, createdAt");
    }

    @Test
    @DisplayName("has a direction that exists")
    void unknownDirection() {
        assertThatIllegalArgumentException().isThrownBy(() -> sql("id:up")).withMessage("'up' is neither asc nor desc");
    }

    @Test
    @DisplayName("has each column once")
    void repeatedColumn() {
        assertThatIllegalArgumentException().isThrownBy(() -> sql("id,version", "ID:desc"))
                .withMessage("'id' is there twice");
    }
}
