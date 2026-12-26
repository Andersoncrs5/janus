package org.janus.shared.infrastructure.persistence.query;

import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("WaitingRows")
class WaitingRowsTest {

    private static final OffsetDateTime NOW = TestClock.START.atOffset(ZoneOffset.UTC);
    private static final UUID ID = UUID.randomUUID();
    private static final WaitingRows ROWS = new WaitingRows("emails");

    @Test
    @DisplayName("takes the ones that wait for longer, which nobody else is taking")
    void claims() {
        assertThat(ROWS.claim(NOW, NOW.plusMinutes(2), 5)).isEqualTo(new SqlStatement("""
                UPDATE emails SET attempts = attempts + 1, next_attempt_at = ? WHERE (id = ANY (ARRAY(
                SELECT id FROM emails WHERE next_attempt_at <= ? AND expires_at > ?
                ORDER BY next_attempt_at LIMIT ? FOR UPDATE SKIP LOCKED))) RETURNING *""",
                List.of(NOW.plusMinutes(2), NOW, NOW, 5)));
    }

    @Test
    @DisplayName("sends one to the end of the line, or away")
    void goesOn() {
        assertThat(ROWS.postpone(ID, NOW)).isEqualTo(
                new SqlStatement("UPDATE emails SET next_attempt_at = ? WHERE id = ?", List.of(NOW, ID)));
        assertThat(ROWS.delete(ID)).isEqualTo(new SqlStatement("DELETE FROM emails WHERE id = ?", List.of(ID)));
    }
}
