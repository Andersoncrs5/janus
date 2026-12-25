package org.janus.modules.audit.application.service.chain;

import org.janus.modules.audit.AuditSamples;
import org.janus.modules.audit.domain.chain.ChainEnd;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.port.out.AuditChainRepository;
import org.janus.shared.domain.retention.History;
import org.janus.shared.domain.retention.Retention;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ForgetAuditRecordsUseCase")
class ForgetAuditRecordsUseCaseTest {

    private static final int BATCH = 1_000;
    private static final Duration OLD = Duration.ofDays(10);
    private static final Duration YOUNG = Duration.ofDays(9);

    @Mock
    AuditChainRepository repository;

    @Mock
    ChainEnds ends;

    TestClock clock = new TestClock();
    Retention retention = Retention.of(Duration.ofHours(228));
    ForgetAuditRecordsUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new ForgetAuditRecordsUseCase(repository, ends, AuditSamples.signatures(),
                history -> history == History.AUDIT_LOG ? retention : Retention.of(Duration.ZERO), clock);
        lenient().when(ends.find(ChainEnd.FORGOTTEN)).thenReturn(Optional.empty());
    }

    /**
     * @param ages how long ago each record happened. The records are kept for nine days and a half
     */
    private List<ChainedRecord> found(long after, Duration... ages) {
        List<ChainedRecord> chain = new ArrayList<>();
        ChainPlace last = new ChainPlace(after, after == 0 ? null : "the-hash");
        for (Duration age : ages) {
            SignedRecord record = AuditSamples.signatures()
                    .sign(AuditSamples.record().occurredAt(clock.now().minus(age)).build());
            chain.add(ChainedRecord.after(last, record));
            last = chain.getLast().place();
        }
        when(repository.findChained(after, Long.MAX_VALUE, BATCH)).thenReturn(chain);
        return chain;
    }

    private void assertForgotten(ChainedRecord last) {
        InOrder order = inOrder(repository, ends);
        order.verify(repository).deleteUpTo(last.place().position());
        order.verify(ends).move(ChainEnd.FORGOTTEN, last.place());
    }

    @Test
    @DisplayName("deletes nothing when the audit log stays for ever")
    void keepsAll() {
        retention = new Retention(false, Duration.ZERO);

        assertThat(useCase.execute()).isZero();

        verifyNoInteractions(repository, ends);
    }

    private void assertNothingForgotten() {
        assertThat(useCase.execute()).isZero();
        verify(repository, never()).deleteUpTo(anyLong());
        verify(ends, never()).move(any(), any());
    }

    @Test
    @DisplayName("deletes the records that are too old, and says where the others start")
    void forgets() {
        List<ChainedRecord> chain = found(0, OLD, OLD, YOUNG);

        assertThat(useCase.execute()).isEqualTo(2);

        assertForgotten(chain.get(1));
    }

    @Test
    @DisplayName("goes on where it stopped the last time")
    void goesOn() {
        when(ends.find(ChainEnd.FORGOTTEN)).thenReturn(Optional.of(new ChainPlace(41, "the-hash")));
        List<ChainedRecord> chain = found(41, OLD, YOUNG);

        useCase.execute();

        assertForgotten(chain.getFirst());
    }

    @Test
    @DisplayName("keeps every record after the first one that stays, also when a clock was wrong")
    void wrongClock() {
        List<ChainedRecord> chain = found(0, OLD, YOUNG, OLD);

        useCase.execute();

        assertForgotten(chain.getFirst());
    }

    @Test
    @DisplayName("does not delete a record that somebody made look old, because nobody would notice it anymore")
    void changedRecord() {
        List<ChainedRecord> chain = found(0, YOUNG);
        AuditRecord older = AuditSamples.record().occurredAt(clock.now().minus(OLD)).build();
        SignedRecord changed = new SignedRecord(older, chain.getFirst().signed().signature());
        when(repository.findChained(0, Long.MAX_VALUE, BATCH))
                .thenReturn(List.of(ChainedRecord.after(ChainPlace.START, changed)));

        assertNothingForgotten();
    }

    @Test
    @DisplayName("does not trust the hash of a record that does not fit it")
    void changedHash() {
        ChainedRecord first = found(0, OLD).getFirst();
        when(repository.findChained(0, Long.MAX_VALUE, BATCH))
                .thenReturn(List.of(new ChainedRecord(first.signed(), first.previous(), "another-hash")));

        assertNothingForgotten();
    }

    @Test
    @DisplayName("has nothing to do while every record is young")
    void nothing() {
        found(0, YOUNG);

        assertNothingForgotten();
    }

    @Test
    @DisplayName("deletes some of them at a time")
    void fullBatch() {
        found(0, Collections.nCopies(BATCH, OLD).toArray(Duration[]::new));

        assertThat(useCase.execute()).isEqualTo(BATCH);
    }
}
