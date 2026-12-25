package org.janus.modules.audit.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.audit.AuditSamples;
import org.janus.modules.audit.domain.chain.ChainEnd;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.chain.SignedPlace;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.janus.modules.audit.port.out.AuditChainRepository;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("AuditChainRepositoryJdbc")
class AuditChainRepositoryJdbcTest {

    @Inject
    AuditChainRepository repository;

    @Inject
    AuditLogRepository auditLog;

    @Inject
    JdbcExecutor jdbc;

    /**
     * Only for the transaction of the test, which each of them has to call for itself.
     */
    private void startEmpty() {
        run("DELETE FROM audit_logs");
        run("DELETE FROM audit_chain_ends");
    }

    private int run(String sql) {
        return jdbc.execute(new SqlStatement(sql, List.of()));
    }

    private List<String> waiting(int limit) {
        return repository.findWaiting(limit).stream().map(signed -> signed.record().event()).toList();
    }

    @Test
    @DisplayName("gives the records that wait for their place, in the order they were written")
    void waiting() {
        startEmpty();
        List.of("a", "b", "c").forEach(event -> auditLog.insert(AuditSamples.signed(event)));

        assertThat(repository.hasRecords()).as("none has a place yet").isFalse();
        assertThat(waiting(2)).containsExactly("a", "b");

        List<SignedRecord> first = repository.findWaiting(2);
        assertThat(first).allMatch(AuditSamples.signatures()::isRight, "still have the right signature");
        ChainedRecord a = ChainedRecord.after(ChainPlace.START, first.getFirst());
        repository.saveAll(List.of(a, ChainedRecord.after(a.place(), first.getLast())));

        assertThat(repository.hasRecords()).isTrue();
        assertThat(waiting(10)).containsExactly("c");
    }

    @Test
    @DisplayName("does not let anybody change a record that has its place")
    void unchangeable() {
        startEmpty();
        auditLog.insert(AuditSamples.signed("a"));
        repository.saveAll(List.of(
                ChainedRecord.after(ChainPlace.START, repository.findWaiting(1).getFirst())));

        assertThatThrownBy(() -> run("UPDATE audit_logs SET event = 'b'"))
                .hasRootCauseMessage("ERROR: A record of the audit log cannot change");
    }

    @Test
    @DisplayName("keeps one place for each end of the chain")
    void ends() {
        startEmpty();
        ChainPlace place = new ChainPlace(42, "the-hash");
        assertThat(repository.findEnd(ChainEnd.NEWEST)).isEmpty();

        repository.saveEnd(ChainEnd.NEWEST, new ChainPlace(41, "older"), "old signature");
        repository.saveEnd(ChainEnd.NEWEST, place, "signature");

        assertThat(repository.findEnd(ChainEnd.NEWEST)).contains(new SignedPlace(place, "signature"));
        assertThat(repository.findEnd(ChainEnd.FORGOTTEN)).isEmpty();
    }

    @Test
    @DisplayName("reads the records in the order of their places, and counts the ones that wait")
    void chained() {
        startEmpty();
        List.of("a", "b", "c", "d").forEach(event -> auditLog.insert(AuditSamples.signed(event)));
        List<ChainedRecord> chain = new ArrayList<>();
        ChainPlace last = ChainPlace.START;
        for (SignedRecord record : repository.findWaiting(3).reversed()) {
            chain.add(ChainedRecord.after(last, record));
            last = chain.getLast().place();
        }
        repository.saveAll(chain);

        assertThat(repository.findChained(0, 3, 10)).isEqualTo(chain).allMatch(ChainedRecord::hasRightHash);
        assertThat(repository.findChained(0, 2, 10)).isEqualTo(chain.subList(0, 2));
        assertThat(repository.findChained(1, 3, 1)).isEqualTo(chain.subList(1, 2));
        assertThat(repository.countWaiting()).isOne();
    }
}
