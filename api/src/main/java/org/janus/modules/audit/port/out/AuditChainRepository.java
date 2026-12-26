package org.janus.modules.audit.port.out;

import org.janus.modules.audit.domain.chain.ChainEnd;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.chain.SignedPlace;
import org.janus.modules.audit.domain.chain.SignedRecord;

import java.util.List;
import java.util.Optional;

public interface AuditChainRepository {

    /**
     * @return the records that have no place yet, in the order that they were written
     */
    List<SignedRecord> findWaiting(int limit);

    long countWaiting();

    void saveAll(List<ChainedRecord> records);

    /**
     * @param after the place before the first one that matters
     * @param upTo  the last place that matters
     * @return the records in the order of their places
     */
    List<ChainedRecord> findChained(long after, long upTo, int limit);

    void deleteUpTo(long position);

    /**
     * @return whether any record has a place
     */
    boolean hasRecords();

    Optional<SignedPlace> findEnd(ChainEnd end);

    void saveEnd(ChainEnd end, ChainPlace place, String signature);
}
