package org.janus.modules.audit.application.service.chain;

import org.janus.modules.audit.AuditSamples;
import org.janus.modules.audit.domain.chain.ChainEnd;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.chain.IntegrityProblem;
import org.janus.modules.audit.domain.chain.IntegrityReport;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.janus.modules.audit.port.out.AuditChainRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CheckAuditLogUseCase")
class CheckAuditLogUseCaseTest {

    private static final int BATCH = 1_000;

    @Mock
    AuditChainRepository repository;

    @Mock
    ChainEnds ends;

    @Spy
    RecordSignatures signatures = AuditSamples.signatures();

    @InjectMocks
    CheckAuditLogUseCase useCase;

    private final List<ChainedRecord> chain = AuditSamples.chain("a", "b", "c", "d", "e");

    /**
     * @param found what is still in the database of the chain "a" to "e"
     */
    private IntegrityReport check(List<ChainedRecord> found) {
        return check(found, chain.getLast().place());
    }

    private IntegrityReport check(List<ChainedRecord> found, ChainPlace newest) {
        when(ends.find(ChainEnd.NEWEST)).thenReturn(Optional.of(newest));
        when(ends.find(ChainEnd.FORGOTTEN)).thenReturn(Optional.empty());
        when(repository.findChained(anyLong(), anyLong(), eq(BATCH))).then(call -> found.stream()
                .filter(record -> record.place().position() > call.<Long>getArgument(0))
                .filter(record -> record.place().position() <= call.<Long>getArgument(1))
                .limit(BATCH)
                .toList());
        return useCase.execute();
    }

    private List<ChainedRecord> without(int... positions) {
        return chain.stream()
                .filter(record -> IntStream.of(positions).noneMatch(it -> it == record.place().position()))
                .toList();
    }

    private List<ChainedRecord> with(ChainedRecord changed) {
        return chain.stream()
                .map(record -> record.place().position() == changed.place().position() ? changed : record)
                .toList();
    }

    private static IntegrityProblem changed(long from, long to) {
        return new IntegrityProblem(IntegrityProblem.Kind.CHANGED, from, to);
    }

    @Nested
    @DisplayName("an intact log")
    class Intact {

        @Test
        @DisplayName("finds nothing wrong with what the application wrote")
        void intact() {
            when(repository.countWaiting()).thenReturn(2L);

            assertThat(check(chain))
                    .returns(true, IntegrityReport::isIntact)
                    .returns(5L, IntegrityReport::records)
                    .returns(2L, IntegrityReport::waiting)
                    .returns(chain.getLast().place(), IntegrityReport::last);
        }

        @Test
        @DisplayName("reads the records some at a time")
        void batches() {
            String[] events = Collections.nCopies(BATCH + 1, "door.opened").toArray(String[]::new);
            List<ChainedRecord> many = AuditSamples.chain(events);

            IntegrityReport report = check(many, many.getLast().place());

            assertThat(report.problems()).isEmpty();
            assertThat(report.records()).isEqualTo(BATCH + 1);
            InOrder order = inOrder(repository);
            order.verify(repository).findChained(0, BATCH + 1, BATCH);
            order.verify(repository).findChained(BATCH, BATCH + 1, BATCH);
        }

        @Test
        @DisplayName("has nothing to say about a log without records")
        void empty() {
            when(ends.find(any())).thenReturn(Optional.empty());
            when(repository.findChained(0, Long.MAX_VALUE, BATCH)).thenReturn(List.of());

            assertThat(useCase.execute())
                    .returns(true, IntegrityReport::isIntact)
                    .returns(0L, IntegrityReport::records)
                    .returns(ChainPlace.START, IntegrityReport::last);
        }

        @Test
        @DisplayName("does not miss the records that are gone because they were too old, not even the ones that go now")
        void forgotten() {
            when(ends.find(ChainEnd.NEWEST)).thenReturn(Optional.of(chain.getLast().place()));
            when(ends.find(ChainEnd.FORGOTTEN)).thenReturn(
                    Optional.of(chain.get(0).place()), Optional.of(chain.get(2).place()));
            when(repository.findChained(1, 5, BATCH)).thenReturn(chain.subList(3, 5));

            assertThat(useCase.execute())
                    .returns(true, IntegrityReport::isIntact)
                    .returns(2L, IntegrityReport::records);
        }
    }

    @Nested
    @DisplayName("a log that somebody changed")
    class Changed {

        static Stream<Arguments> removals() {
            return Stream.of(
                    argumentSet("in the middle", new int[]{2, 3}, List.of(missing(2, 3))),
                    argumentSet("at the start", new int[]{1}, List.of(missing(1, 1))),
                    argumentSet("at the end", new int[]{4, 5}, List.of(missing(4, 5))),
                    argumentSet("here and there", new int[]{1, 3, 5}, List.of(missing(1, 1), missing(3, 3), missing(5, 5))),
                    argumentSet("everywhere", new int[]{1, 2, 3, 4, 5}, List.of(missing(1, 5))));
        }

        private static IntegrityProblem missing(long from, long to) {
            return new IntegrityProblem(IntegrityProblem.Kind.MISSING, from, to);
        }

        @ParameterizedTest
        @MethodSource("removals")
        @DisplayName("notices the records that are missing")
        void missing(int[] removed, List<IntegrityProblem> expected) {
            assertThat(check(without(removed)).problems()).isEqualTo(expected);
        }

        @Test
        @DisplayName("notices a record that says something else, whoever calculated its hash again")
        void changedRecord() {
            ChainedRecord third = chain.get(2);
            SignedRecord other = new SignedRecord(
                    AuditSamples.record().event("window.opened").build(), third.signed().signature());

            assertThat(check(with(new ChainedRecord(other, third.previous(), third.hash()))).problems())
                    .as("only the record").containsExactly(changed(3, 3));
            assertThat(check(with(ChainedRecord.after(third.previous(), other))).problems())
                    .as("the record and its hash").containsExactly(changed(3, 3));
        }

        @Test
        @DisplayName("notices a record that the application did not write")
        void strangeRecord() {
            ChainedRecord third = chain.get(2);
            SignedRecord strange = new SignedRecord(third.signed().record(), "not a signature");

            assertThat(check(with(ChainedRecord.after(third.previous(), strange))).problems())
                    .containsExactly(changed(3, 3));
        }

        @Test
        @DisplayName("notices a record that does not follow the one before it")
        void brokenLink() {
            ChainedRecord third = chain.get(2);

            assertThat(check(with(ChainedRecord.after(new ChainPlace(2, "another-hash"), third.signed()))).problems())
                    .containsExactly(changed(3, 3));
        }

        @Test
        @DisplayName("tells about many changed records in a row at once")
        void changedRecords() {
            List<ChainedRecord> found = chain.stream()
                    .map(record -> record.place().position() < 3 ? record
                            : new ChainedRecord(new SignedRecord(record.signed().record(), null),
                                    record.previous(), record.hash()))
                    .toList();

            assertThat(check(found).problems()).containsExactly(changed(3, 5));
        }

        @Test
        @DisplayName("notices a chain that somebody calculated again after removing a record")
        void rewritten() {
            List<ChainedRecord> shorter = AuditSamples.chain("a", "b", "d", "e", "e");

            assertThat(check(shorter).problems())
                    .containsExactly(new IntegrityProblem(IntegrityProblem.Kind.END_CHANGED, 5, 5));
        }

        @Test
        @DisplayName("notices that nobody can tell anymore where the chain ends")
        void unknownEnd() {
            when(ends.find(any())).thenReturn(Optional.empty());
            when(repository.findChained(0, Long.MAX_VALUE, BATCH)).thenReturn(chain.subList(0, 3));

            assertThat(useCase.execute().problems())
                    .containsExactly(new IntegrityProblem(IntegrityProblem.Kind.END_CHANGED, 3, 3));
        }

        @Test
        @DisplayName("tells about a hundred problems at most")
        void manyProblems() {
            List<ChainedRecord> many = AuditSamples.chain(Collections.nCopies(500, "a").toArray(String[]::new));

            IntegrityReport report = check(
                    many.stream().filter(it -> it.place().position() % 2 == 0).toList(), many.getLast().place());

            assertThat(report.problems()).hasSize(100).startsWith(missing(1, 1), missing(3, 3));
            assertThat(report.isIntact()).isFalse();
        }
    }
}
