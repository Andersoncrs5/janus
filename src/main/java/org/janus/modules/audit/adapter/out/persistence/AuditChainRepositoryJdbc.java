package org.janus.modules.audit.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.chain.ChainEnd;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.chain.SignedPlace;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.janus.modules.audit.port.out.AuditChainRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.shared.infrastructure.persistence.query.Update;
import org.janus.shared.infrastructure.persistence.queue.HasQueue;
import org.janus.shared.infrastructure.persistence.queue.Queue;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
@RequiredArgsConstructor
public class AuditChainRepositoryJdbc implements AuditChainRepository, HasQueue {

    private static final String ENDS = "audit_chain_ends";

    private final JdbcExecutor jdbc;

    @Override
    public List<SignedRecord> findWaiting(int limit) {
        return jdbc.list(waiting().orderBy("id").limit(limit).toSql(), AuditRows::signedRecordOf);
    }

    @Override
    public long countWaiting() {
        return jdbc.count(waiting().toCount());
    }

    private static Select waiting() {
        return new Select(AuditRows.TABLE).and("position IS NULL");
    }

    @Override
    public void saveAll(List<ChainedRecord> records) {
        jdbc.executeAll(records.stream().map(AuditChainRepositoryJdbc::givePlace).toList());
    }

    private static SqlStatement givePlace(ChainedRecord chained) {
        return new Update(AuditRows.TABLE)
                .set("position", chained.place().position())
                .set("previous_hash", chained.previous().hash())
                .set("hash", chained.hash())
                .where("id", chained.signed().record().id())
                .toSql();
    }

    @Override
    public List<ChainedRecord> findChained(long after, long upTo, int limit) {
        return jdbc.list(new Select(AuditRows.TABLE)
                .and("position > ?", after)
                .and("position <= ?", upTo)
                .orderBy("position")
                .limit(limit)
                .toSql(), AuditRows::chainedRecordOf);
    }

    @Override
    public void deleteUpTo(long position) {
        jdbc.execute(new Delete(AuditRows.TABLE).and("position <= ?", position).toSql());
    }

    @Override
    public boolean hasRecords() {
        return jdbc.exists(new Select(AuditRows.TABLE).and("position IS NOT NULL").toExists());
    }

    @Override
    public Optional<SignedPlace> findEnd(ChainEnd end) {
        return jdbc.first(new Select(ENDS).where("name", end.name()).toSql(), rs -> new SignedPlace(
                new ChainPlace(rs.getLong("position"), rs.getString("hash")), rs.getString("signature")));
    }

    @Override
    public void saveEnd(ChainEnd end, ChainPlace place, String signature) {
        int updated = jdbc.execute(
                fill(new Update(ENDS).where("name", end.name()), place, signature).toSql());
        if (updated == 0) {
            jdbc.execute(fill(new Insert(ENDS).set("name", end.name()), place, signature).toSql());
        }
    }

    private static <T extends Columns> T fill(T columns, ChainPlace place, String signature) {
        columns.set("position", place.position())
                .set("hash", place.hash())
                .set("signature", signature);
        return columns;
    }

    @Override
    public Queue queue() {
        return new Queue("audit-records", AuditRows.TABLE, "occurred_at", "position IS NULL");
    }
}
