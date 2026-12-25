package org.janus.modules.identity.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.port.out.PasswordHistoryRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class PasswordHistoryRepositoryJdbc implements PasswordHistoryRepository, HasPersonalData {

    private static final String INSERT = """
            INSERT INTO user_password_history (user_id, password_hash, created_at)
            VALUES (?, ?, clock_timestamp())
            """;
    private static final String FIND_LAST = """
            SELECT password_hash FROM user_password_history
            WHERE user_id = ?
            ORDER BY created_at DESC, id DESC
            LIMIT ?
            """;
    private static final String DELETE_ALL_BUT_LAST = """
            DELETE FROM user_password_history
            WHERE user_id = ? AND id NOT IN (
                SELECT id FROM user_password_history
                WHERE user_id = ?
                ORDER BY created_at DESC, id DESC
                LIMIT ?)
            """;

    private final JdbcExecutor jdbc;

    @Override
    public void insert(UUID userId, String passwordHash) {
        jdbc.execute(new SqlStatement(INSERT, List.of(userId, passwordHash)));
    }

    @Override
    public List<String> findLast(UUID userId, int limit) {
        return jdbc.list(new SqlStatement(FIND_LAST, List.of(userId, limit)), rs -> rs.getString("password_hash"));
    }

    @Override
    public void deleteAllButLast(UUID userId, int kept) {
        jdbc.execute(new SqlStatement(DELETE_ALL_BUT_LAST, List.of(userId, userId, kept)));
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted("user_password_history")
                .withName("passwords")
                .copying("created_at AS chosen_at");
    }
}
