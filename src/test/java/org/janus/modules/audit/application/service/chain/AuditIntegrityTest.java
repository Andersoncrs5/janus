package org.janus.modules.audit.application.service.chain;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.audit.AuditSamples;
import org.janus.modules.audit.domain.chain.IntegrityProblem;
import org.janus.modules.audit.domain.chain.IntegrityReport;
import org.janus.modules.audit.port.in.chain.IChainAuditRecordsUseCase;
import org.janus.modules.audit.port.in.chain.ICheckAuditLogUseCase;
import org.janus.modules.audit.port.in.chain.IForgetAuditRecordsUseCase;
import org.janus.modules.audit.port.in.record.IRecordAuditUseCase;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.modules.identity.domain.event.UserCreated;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("The check of the audit log")
class AuditIntegrityTest {

    private static final int RECORDS = 5;
    private static final Provenance PROVENANCE =
            new Provenance(null, new ClientInfo("203.0.113.9", "Navegação"), "0af7651916cd43dd8448eb211c80319c");

    @Inject
    IRecordAuditUseCase recordAudit;

    @Inject
    IChainAuditRecordsUseCase chainRecords;

    @Inject
    ICheckAuditLogUseCase checkLog;

    @Inject
    IForgetAuditRecordsUseCase forgetRecords;

    @Inject
    AuditLogRepository auditLog;

    @Inject
    RecordSignatures signatures;

    @Inject
    JdbcExecutor jdbc;

    private int run(String sql) {
        return jdbc.execute(new SqlStatement(sql, List.of()));
    }

    /**
     * Only for the transaction of the test.
     */
    private void startEmpty() {
        run("DELETE FROM audit_logs");
        run("DELETE FROM audit_chain_ends");
    }

    /**
     * A log that lets everything happen to it.
     */
    private void startWithFiveRecords() {
        startEmpty();
        run("ALTER TABLE audit_logs DISABLE TRIGGER USER");
        for (int i = 0; i < RECORDS; i++) {
            recordAudit.execute(new UserCreated(UUID.randomUUID()), PROVENANCE);
        }
        chainRecords.execute();
    }

    @Test
    @DisplayName("finds what the application wrote as it was, with what the database did to it")
    void intact() {
        startWithFiveRecords();

        assertThat(checkLog.execute())
                .returns(true, IntegrityReport::isIntact)
                .returns(5L, IntegrityReport::records)
                .returns(0L, IntegrityReport::waiting);
    }

    static Stream<Arguments> attacks() {
        return Stream.of(
                argumentSet("another user", "UPDATE audit_logs SET subject = 'ana' WHERE position = 2",
                        IntegrityProblem.Kind.CHANGED, 2, 2),
                argumentSet("another time", "UPDATE audit_logs SET occurred_at = occurred_at - INTERVAL '1 microsecond'"
                        + " WHERE position = 3", IntegrityProblem.Kind.CHANGED, 3, 3),
                argumentSet("a space in the data", "UPDATE audit_logs SET data = (data::text || ' ')::json"
                        + " WHERE position = 5", IntegrityProblem.Kind.CHANGED, 5, 5),
                argumentSet("no record", "DELETE FROM audit_logs WHERE position = 4",
                        IntegrityProblem.Kind.MISSING, 4, 4),
                argumentSet("no last records", "DELETE FROM audit_logs WHERE position > 3",
                        IntegrityProblem.Kind.MISSING, 4, 5),
                argumentSet("another end", "UPDATE audit_chain_ends SET position = 4",
                        IntegrityProblem.Kind.END_CHANGED, 5, 5));
    }

    @ParameterizedTest
    @MethodSource("attacks")
    @DisplayName("finds what somebody else did in the database")
    void changed(String sql, IntegrityProblem.Kind kind, long from, long to) {
        startWithFiveRecords();

        assertThat(run(sql)).isPositive();

        assertThat(checkLog.execute().problems()).containsExactly(new IntegrityProblem(kind, from, to));
    }

    @Test
    @DisplayName("finds a record that somebody added, which gets a place like the others")
    void added() {
        startWithFiveRecords();
        run("INSERT INTO audit_logs (occurred_at, event, outcome, actor_type, data)"
                + " VALUES (now(), 'user.created', 'success', 'system', '{}')");

        chainRecords.execute();

        assertThat(checkLog.execute().problems())
                .containsExactly(new IntegrityProblem(IntegrityProblem.Kind.CHANGED, 6, 6));
    }

    @Test
    @DisplayName("does not miss the records that went because they were too old")
    void forgotten() {
        startEmpty();
        OffsetDateTime now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        for (int days : new int[]{800, 731, 729, 0}) {
            auditLog.insert(signatures.sign(AuditSamples.record().occurredAt(now.minusDays(days)).build()));
        }
        chainRecords.execute();

        forgetRecords.execute();

        assertThat(checkLog.execute())
                .returns(true, IntegrityReport::isIntact)
                .returns(2L, IntegrityReport::records)
                .returns(4L, report -> report.last().position());
    }
}
