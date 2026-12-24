package org.janus.modules.audit.domain.chain;

import java.util.List;

/**
 * What a check of the whole audit log found.
 *
 * @param records  how many records it read
 * @param waiting  how many records have no place in the chain yet. It is always a small number
 * @param last     the last record. A later check that ends before it means that somebody cut the log
 * @param problems the first ones, in the order of their places
 */
public record IntegrityReport(long records, long waiting, ChainPlace last, List<IntegrityProblem> problems) {

    public boolean isIntact() {
        return problems.isEmpty();
    }
}
