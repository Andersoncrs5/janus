package org.janus.shared.infrastructure.persistence.query;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

@Tag("unit")
@DisplayName("Write statements")
class WriteStatementsTest {

    @Nested
    @DisplayName("Insert")
    class InsertStatement {

        @Test
        @DisplayName("leaves null columns to the database default")
        void omitsNullColumns() {
            SqlStatement statement = new Insert("roles")
                    .set("name", "Auditor")
                    .set("description", null)
                    .setOnInsert("created_by", 9)
                    .returning("version", "created_at")
                    .toSql();

            assertThat(statement.sql())
                    .isEqualTo("INSERT INTO roles (name, created_by) VALUES (?, ?) RETURNING version, created_at");
            assertThat(statement.parameters()).containsExactly("Auditor", 9);
        }

        @Test
        @DisplayName("can ignore rows that already exist")
        void ignoresConflicts() {
            assertThat(new Insert("messages").set("message_key", "k").onConflictDoNothing().returning("id").toSql().sql())
                    .isEqualTo("INSERT INTO messages (message_key) VALUES (?) ON CONFLICT DO NOTHING RETURNING id");
        }
    }

    @Nested
    @DisplayName("Update")
    class UpdateStatement {

        @Test
        @DisplayName("binds the new values before the conditions, whatever the call order")
        void bindsValuesBeforeConditions() {
            SqlStatement statement = new Update("roles")
                    .where("id", 1)
                    .set("name", "Auditor")
                    .set("description", null)
                    .setOnInsert("created_by", 9)
                    .setExpression("version = version + 1")
                    .and("version = ?", 4L)
                    .returning("version")
                    .toSql();

            assertThat(statement.sql()).isEqualTo(
                    "UPDATE roles SET name = ?, description = ?, version = version + 1"
                            + " WHERE id = ? AND (version = ?) RETURNING version");
            assertThat(statement.parameters()).isEqualTo(Arrays.asList("Auditor", null, 1, 4L));
        }

        @Test
        @DisplayName("refuses to touch every row by accident")
        void refusesToUpdateEveryRow() {
            assertThatIllegalStateException()
                    .isThrownBy(() -> new Update("roles").set("name", "x").toSql())
                    .withMessageContaining("roles");
        }

        @Test
        @DisplayName("rejects a null key")
        void rejectsNullKey() {
            assertThatIllegalArgumentException().isThrownBy(() -> new Update("roles").where("id", null));
        }
    }

    @Nested
    @DisplayName("Delete")
    class DeleteStatement {

        @Test
        @DisplayName("deletes the rows that match")
        void deletesMatchingRows() {
            SqlStatement statement = new Delete("roles").where("id", 1).toSql();

            assertThat(statement.sql()).isEqualTo("DELETE FROM roles WHERE id = ?");
            assertThat(statement.parameters()).containsExactly(1);
        }

        @Test
        @DisplayName("says what it deleted")
        void returnsColumns() {
            assertThat(new Delete("roles").where("id", 1).returning("slug", "name").toSql().sql())
                    .isEqualTo("DELETE FROM roles WHERE id = ? RETURNING slug, name");
        }

        @Test
        @DisplayName("refuses to empty the table by accident")
        void refusesToDeleteEveryRow() {
            assertThatIllegalStateException()
                    .isThrownBy(() -> new Delete("roles").toSql())
                    .withMessageContaining("roles");
        }
    }
}
