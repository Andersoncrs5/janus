package org.janus.modules.retention.application.service;

import org.janus.modules.retention.domain.RetentionRule;
import org.janus.modules.retention.port.out.RetentionRuleRepository;
import org.janus.shared.domain.retention.History;
import org.janus.shared.domain.retention.Retention;
import org.janus.shared.infrastructure.properties.RetentionProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RetentionRules")
class RetentionRulesTest {

    @Mock
    RetentionRuleRepository repository;

    private RetentionRules rules(Map<String, String> settings) {
        Map<String, String> all = new HashMap<>(Map.of("janus.retention.keep-logs-at-least", "P184D"));
        settings.forEach((name, value) -> all.put("janus.retention.histories." + name, value));
        return new RetentionRules(repository, ConfigMappings.of(RetentionProperties.class, all));
    }

    @Nested
    @DisplayName("of a history")
    class Of {

        @Test
        @DisplayName("are the ones of the settings until an operator changes them")
        void fromSettings() {
            RetentionRules rules = rules(Map.of("inbox.delete-old", "false", "inbox.keep-for", "P30D"));

            assertThat(rules.of(History.INBOX)).isEqualTo(new Retention(false, Duration.ofDays(30)));
        }

        @Test
        @DisplayName("are the ones of the operator after that")
        void fromOperator() {
            RetentionRules rules = rules(Map.of("inbox.delete-old", "false", "inbox.keep-for", "P30D"));
            when(repository.find(History.INBOX)).thenReturn(Optional.of(new RetentionRule(History.INBOX, true, 7, 1)));

            assertThat(rules.of(History.INBOX)).isEqualTo(new Retention(true, Duration.ofDays(7)));
        }

        @ParameterizedTest
        @EnumSource(value = History.class, names = {"ACCESS_RECORDS", "AUDIT_LOG", "REQUEST_LOG"})
        @DisplayName("keep a log for the least time, although an operator chose less before the settings asked for it")
        void leastTime(History log) {
            RetentionRules rules = rules(Map.of(log.getValue() + ".keep-for", "P730D"));
            when(repository.find(log)).thenReturn(Optional.of(new RetentionRule(log, true, 7, 1)));

            assertThat(rules.of(log)).isEqualTo(new Retention(true, Duration.ofDays(184)));
        }
    }

    @Nested
    @DisplayName("when Janus starts")
    class Start {

        @Test
        @DisplayName("are good with a log that stays long enough")
        void goodSettings() {
            RetentionRules rules = rules(Map.of("audit-log.keep-for", "P184D", "inbox.keep-for", "P1D"));

            assertThatCode(rules::check).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("stop it when the settings contradict each other")
        void logTooShort() {
            RetentionRules rules = rules(Map.of("request-log.keep-for", "P7D"));

            assertThatThrownBy(rules::check)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("janus.retention.histories.request-log.keep-for is 7 days,"
                            + " and janus.retention.keep-logs-at-least asks for 184");
        }
    }
}
