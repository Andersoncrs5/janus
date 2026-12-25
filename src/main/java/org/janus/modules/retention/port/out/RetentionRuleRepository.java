package org.janus.modules.retention.port.out;

import org.janus.modules.retention.domain.RetentionRule;
import org.janus.shared.domain.retention.History;

import java.util.Optional;

/**
 * What operators chose.
 */
public interface RetentionRuleRepository {

    Optional<RetentionRule> find(History history);

    Optional<RetentionRule> findForUpdate(History history);

    /**
     * @return the rule with its next version
     * @throws org.janus.shared.domain.exception.OptimisticLockException when somebody changed it in the meantime
     */
    RetentionRule save(RetentionRule rule);

    void delete(History history);
}
