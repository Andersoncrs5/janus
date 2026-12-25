package org.janus.modules.retention.application.service;

import io.quarkus.runtime.Startup;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.retention.domain.RetentionRule;
import org.janus.modules.retention.port.out.RetentionRuleRepository;
import org.janus.shared.domain.retention.History;
import org.janus.shared.domain.retention.Retention;
import org.janus.shared.domain.retention.Retentions;
import org.janus.shared.infrastructure.properties.RetentionProperties;

import java.time.Duration;

/**
 * What operators chose comes before the settings, and no log stays for less than the least time.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class RetentionRules implements Retentions {

    private static final Duration DAY = Duration.ofDays(1);

    private final RetentionRuleRepository repository;
    private final RetentionProperties properties;

    /**
     * Two settings that contradict each other are a mistake, and the wrong one of them could delete a log for good.
     */
    @Startup
    void check() {
        properties.histories().keySet().forEach(history -> {
            int days = settingsOf(history).keepForDays();
            int minimum = minimumDaysOf(history);
            if (days < minimum) {
                throw new IllegalStateException(("janus.retention.histories.%s.keep-for is %d days,"
                        + " and janus.retention.keep-logs-at-least asks for %d")
                        .formatted(history.getValue(), days, minimum));
            }
        });
    }

    @Override
    public Retention of(History history) {
        return current(history).retention();
    }

    /**
     * An operator may have chosen less than what the settings ask for today.
     */
    RetentionRule current(History history) {
        return repository.find(history).map(this::raised).orElseGet(() -> settingsOf(history));
    }

    RetentionRule raised(RetentionRule rule) {
        int days = Math.max(rule.keepForDays(), minimumDaysOf(rule.history()));
        return rule.toBuilder().keepForDays(days).build();
    }

    RetentionRule settingsOf(History history) {
        RetentionProperties.Settings settings = properties.histories().get(history);
        return new RetentionRule(history, settings.deleteOld(), daysOf(settings.keepFor()), 0);
    }

    int minimumDaysOf(History history) {
        return history.isLog() ? daysOf(properties.keepLogsAtLeast()) : 1;
    }

    private static int daysOf(Duration time) {
        return Math.toIntExact(Math.ceilDiv(time.toSeconds(), DAY.toSeconds()));
    }
}
