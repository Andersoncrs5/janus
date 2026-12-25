package org.janus.modules.retention.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.retention.domain.RetentionRule;
import org.janus.modules.retention.port.out.RetentionRuleRepository;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.shared.domain.retention.History;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
@RequiredArgsConstructor
public class RetentionRuleRepositoryJdbc implements RetentionRuleRepository {

    private static final String TABLE = "retention_rules";

    private final JdbcExecutor jdbc;

    @Override
    public Optional<RetentionRule> find(History history) {
        return jdbc.first(of(history).toSql(), RetentionRuleRepositoryJdbc::mapRow);
    }

    @Override
    public Optional<RetentionRule> findForUpdate(History history) {
        return jdbc.first(of(history).forUpdate().toSql(), RetentionRuleRepositoryJdbc::mapRow);
    }

    private static Select of(History history) {
        return new Select(TABLE).where("history", history);
    }

    @Override
    public RetentionRule save(RetentionRule rule) {
        SqlStatement upsert = new SqlStatement("""
                INSERT INTO retention_rules AS rule (history, deletes_old, keep_for_days) VALUES (?, ?, ?)
                ON CONFLICT (history) DO UPDATE SET deletes_old = excluded.deletes_old,
                keep_for_days = excluded.keep_for_days, version = rule.version + 1, updated_at = now()
                WHERE rule.version = ? RETURNING *""",
                List.of(rule.history(), rule.deletesOld(), rule.keepForDays(), rule.version()));
        return jdbc.first(upsert, RetentionRuleRepositoryJdbc::mapRow)
                .orElseThrow(() -> new OptimisticLockException(
                        "The retention of " + rule.history().getValue() + " was changed by someone else"));
    }

    @Override
    public void delete(History history) {
        jdbc.execute(new Delete(TABLE).where("history", history).toSql());
    }

    private static RetentionRule mapRow(ResultSet rs) throws SQLException {
        return new RetentionRule(
                EnumValue.of(History.class, rs.getString("history")),
                rs.getBoolean("deletes_old"),
                rs.getInt("keep_for_days"),
                rs.getLong("version"));
    }
}
