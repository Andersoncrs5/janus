package org.janus.modules.audit.application.service.chain;

import org.janus.modules.audit.AuditSamples;
import org.janus.modules.audit.domain.chain.ChainEnd;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.janus.modules.audit.port.out.AuditChainRepository;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ChainAuditRecordsUseCase")
class ChainAuditRecordsUseCaseTest {

    private static final int BATCH = 1_000;
    private static final ChainPlace LAST = new ChainPlace(41, "the-last-hash");

    @Mock
    AdvisoryLock lock;

    @Mock
    AuditChainRepository repository;

    @Mock
    ChainEnds ends;

    @InjectMocks
    ChainAuditRecordsUseCase useCase;

    @Captor
    ArgumentCaptor<List<ChainedRecord>> chained;

    @BeforeEach
    void setUp() {
        lenient().when(lock.tryAcquire("janus.audit-chain")).thenReturn(true);
        lenient().when(ends.find(ChainEnd.NEWEST)).thenReturn(Optional.of(LAST));
    }

    private static List<SignedRecord> records(int count) {
        return Collections.nCopies(count, AuditSamples.signed("door.opened"));
    }

    @Test
    @DisplayName("puts the records that wait after the last one, and moves the end")
    void chains() {
        SignedRecord first = AuditSamples.signed("door.opened");
        SignedRecord second = AuditSamples.signed("door.closed");
        when(repository.findWaiting(BATCH)).thenReturn(List.of(first, second));

        assertThat(useCase.execute()).isFalse();

        InOrder order = inOrder(lock, repository, ends);
        order.verify(lock).tryAcquire("janus.audit-chain");
        order.verify(repository).findWaiting(BATCH);
        order.verify(repository).saveAll(chained.capture());
        List<ChainedRecord> saved = chained.getValue();
        assertThat(saved).extracting(ChainedRecord::signed).containsExactly(first, second);
        assertThat(saved).extracting(ChainedRecord::previous).containsExactly(LAST, saved.getFirst().place());
        assertThat(saved).allMatch(ChainedRecord::hasRightHash);
        order.verify(ends).move(ChainEnd.NEWEST, saved.getLast().place());
    }

    @Test
    @DisplayName("starts the chain when there is none yet")
    void starts() {
        when(repository.findWaiting(BATCH)).thenReturn(records(1));
        when(ends.find(ChainEnd.NEWEST)).thenReturn(Optional.empty());
        when(repository.hasRecords()).thenReturn(false);

        useCase.execute();

        verify(repository).saveAll(chained.capture());
        assertThat(chained.getValue()).extracting(ChainedRecord::previous).containsExactly(ChainPlace.START);
    }

    @Test
    @DisplayName("does not go on from an end that somebody changed, because that would hide the change")
    void brokenEnd() {
        when(repository.findWaiting(BATCH)).thenReturn(records(1));
        when(ends.find(ChainEnd.NEWEST)).thenReturn(Optional.empty());
        when(repository.hasRecords()).thenReturn(true);

        assertThatThrownBy(() -> useCase.execute())
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("The end of the audit log");

        verify(repository, never()).saveAll(any());
        verify(ends, never()).move(any(), any());
    }

    @Test
    @DisplayName("says whether others may be waiting")
    void fullBatch() {
        when(repository.findWaiting(BATCH)).thenReturn(records(BATCH));

        assertThat(useCase.execute()).isTrue();
    }

    @Test
    @DisplayName("changes nothing when nothing waits")
    void nothing() {
        when(repository.findWaiting(BATCH)).thenReturn(List.of());

        assertThat(useCase.execute()).isFalse();

        verify(repository, never()).saveAll(any());
        verifyNoInteractions(ends);
    }

    @Test
    @DisplayName("leaves the work to the instance that is already doing it")
    void oneAtATime() {
        when(lock.tryAcquire("janus.audit-chain")).thenReturn(false);

        assertThat(useCase.execute()).isFalse();

        verifyNoInteractions(repository, ends);
    }
}
