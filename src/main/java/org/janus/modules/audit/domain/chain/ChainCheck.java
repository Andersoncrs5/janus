package org.janus.modules.audit.domain.chain;

import jakarta.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Looks at the records one by one, in the order of their places, and finds what somebody did to them.
 */
public final class ChainCheck {

    private static final int MAX_PROBLEMS = 100;

    private final Predicate<SignedRecord> hasRightSignature;
    private final List<IntegrityProblem> problems = new ArrayList<>();
    private ChainPlace last;
    private boolean isLastRight = true;
    private long records;

    /**
     * @param start the place right before the first record
     */
    public ChainCheck(ChainPlace start, Predicate<SignedRecord> hasRightSignature) {
        this.last = start;
        this.hasRightSignature = hasRightSignature;
    }

    public void add(ChainedRecord record) {
        reportMissing(record.previous().position());
        boolean isRight = hasRightSignature.test(record.signed()) && record.hasRightHash() && isLinked(record);
        last = record.place();
        isLastRight = isRight;
        records++;
        if (!isRight) {
            report(IntegrityProblem.Kind.CHANGED, last.position());
        }
    }

    /**
     * When the record before is not right, it is the one to blame for a link that does not fit.
     */
    private boolean isLinked(ChainedRecord record) {
        ChainPlace previous = record.previous();
        return !isLastRight || previous.position() != last.position() || Objects.equals(previous.hash(), last.hash());
    }

    /**
     * @param newest where the application left the chain, {@code null} when nobody can tell
     */
    public void end(@Nullable ChainPlace newest) {
        if (newest != null) {
            reportMissing(newest.position());
        }
        boolean isRightEnd = newest == null ? last.position() == 0 : !isLastRight || last.equals(newest);
        if (!isRightEnd && (newest == null || last.position() == newest.position())) {
            report(IntegrityProblem.Kind.END_CHANGED, last.position());
        }
    }

    /**
     * Nobody has to miss the records that went because they were too old.
     */
    public void forget(ChainPlace forgotten) {
        problems.removeIf(problem ->
                problem.kind() == IntegrityProblem.Kind.MISSING && problem.to() <= forgotten.position());
    }

    private void reportMissing(long to) {
        if (last.position() < to) {
            add(new IntegrityProblem(IntegrityProblem.Kind.MISSING, last.position() + 1, to));
        }
    }

    private void report(IntegrityProblem.Kind kind, long position) {
        IntegrityProblem before = problems.isEmpty() ? null : problems.getLast();
        if (before != null && before.kind() == kind && before.to() == position - 1) {
            problems.set(problems.size() - 1, new IntegrityProblem(kind, before.from(), position));
        } else {
            add(new IntegrityProblem(kind, position, position));
        }
    }

    private void add(IntegrityProblem problem) {
        if (problems.size() < MAX_PROBLEMS) {
            problems.add(problem);
        }
    }

    public ChainPlace last() {
        return last;
    }

    public long records() {
        return records;
    }

    public List<IntegrityProblem> problems() {
        return List.copyOf(problems);
    }
}
