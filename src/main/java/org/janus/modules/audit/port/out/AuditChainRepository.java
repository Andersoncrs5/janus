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

    void saveAll(List<ChainedRecord> records);

    /**
     * @return whether any record has a place
     */
    boolean hasRecords();

    Optional<SignedPlace> findEnd(ChainEnd end);

    void saveEnd(ChainEnd end, ChainPlace place, String signature);
}
