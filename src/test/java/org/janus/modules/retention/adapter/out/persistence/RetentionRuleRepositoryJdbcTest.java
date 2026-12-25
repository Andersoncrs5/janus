package org.janus.modules.retention.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.retention.domain.RetentionRule;
import org.janus.modules.retention.port.out.RetentionRuleRepository;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.shared.domain.retention.History;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("RetentionRuleRepositoryJdbc")
class RetentionRuleRepositoryJdbcTest {

    @Inject
    RetentionRuleRepository repository;

    @ParameterizedTest
    @EnumSource(History.class)
    @DisplayName("keeps a rule for each history, and forgets it")
    void roundTrip(History history) {
        assertThat(repository.find(history)).isEmpty();

        RetentionRule first = repository.save(new RetentionRule(history, false, 365, 0));
        assertThat(first).isEqualTo(new RetentionRule(history, false, 365, 1));
        RetentionRule second = repository.save(first.toBuilder().deletesOld(true).keepForDays(200).build());

        assertThat(second).isEqualTo(new RetentionRule(history, true, 200, 2));
        assertThat(repository.find(history)).contains(second);
        assertThat(repository.findForUpdate(history)).contains(second);
        repository.delete(history);
        assertThat(repository.find(history)).isEmpty();
    }

    @Test
    @DisplayName("refuses to replace a rule that somebody changed in the meantime")
    void staleRule() {
        repository.save(new RetentionRule(History.INBOX, false, 365, 0));

        assertThatThrownBy(() -> repository.save(new RetentionRule(History.INBOX, true, 10, 0)))
                .isInstanceOf(OptimisticLockException.class);

        assertThat(repository.find(History.INBOX)).get().returns(365, RetentionRule::keepForDays);
    }
}
