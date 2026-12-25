package org.janus.modules.retention.application.service;

import jakarta.enterprise.event.Event;
import org.janus.modules.retention.application.dto.ChangeRetentionDTO;
import org.janus.modules.retention.application.dto.RetentionDTO;
import org.janus.modules.retention.domain.RetentionRule;
import org.janus.modules.retention.domain.event.RetentionChanged;
import org.janus.modules.retention.port.out.RetentionRuleRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.retention.History;
import org.janus.shared.infrastructure.properties.RetentionProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.Snapshots;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.InstanceOfAssertFactories.list;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageRetentionUseCase")
class ManageRetentionUseCaseTest {

    private static final RetentionRule CONFIGURED = new RetentionRule(History.AUDIT_LOG, true, 730, 0);
    private static final RetentionRule CHOSEN = new RetentionRule(History.AUDIT_LOG, true, 365, 4);

    @Mock
    RetentionRuleRepository repository;

    @Mock
    Event<DomainEvent> events;

    @Captor
    ArgumentCaptor<RetentionRule> saved;

    ManageRetentionUseCase useCase;

    @BeforeEach
    void setUp() {
        Map<String, String> settings = Arrays.stream(History.values()).collect(Collectors.toMap(
                history -> "janus.retention.histories." + history.getValue() + ".keep-for", history -> "P730D"));
        settings.put("janus.retention.keep-logs-at-least", "P184D");
        RetentionRules rules = new RetentionRules(repository, ConfigMappings.of(RetentionProperties.class, settings));
        useCase = new ManageRetentionUseCase(repository, rules, Snapshots.changeFinder(), events);
    }

    @Nested
    @DisplayName("shows")
    class Shows {

        @Test
        @DisplayName("every history, with what operators chose and what the settings say")
        void all() {
            when(repository.find(any())).thenReturn(Optional.empty());
            when(repository.find(History.AUDIT_LOG)).thenReturn(Optional.of(CHOSEN));

            assertThat(useCase.findAll())
                    .extracting(RetentionDTO::history, RetentionDTO::keepForDays, RetentionDTO::minimumDays,
                            RetentionDTO::isCustomized)
                    .containsExactly(
                            tuple("access-records", 730, 184, false),
                            tuple("audit-log", 365, 184, true),
                            tuple("request-log", 730, 184, false),
                            tuple("job-runs", 730, 1, false),
                            tuple("inbox", 730, 1, false),
                            tuple("outbox", 730, 1, false),
                            tuple("dead-letters", 730, 1, false));
        }

        @Test
        @DisplayName("one history")
        void one() {
            when(repository.find(History.AUDIT_LOG)).thenReturn(Optional.of(CHOSEN));

            assertThat(useCase.findByName("audit-log").getData())
                    .isEqualTo(new RetentionDTO("audit-log", true, 365, 184, true, 4));
        }
    }

    @Nested
    @DisplayName("changes")
    class Changes {

        @BeforeEach
        void storing() {
            lenient().when(repository.save(any())).thenAnswer(call -> {
                RetentionRule rule = call.getArgument(0);
                return rule.toBuilder().version(rule.version() + 1).build();
            });
        }

        @Test
        @DisplayName("how long a history stays, with the row locked, and tells the others what is different")
        void both() {
            when(repository.findForUpdate(History.AUDIT_LOG)).thenReturn(Optional.of(CHOSEN));

            RetentionDTO changed = useCase.change("audit-log", new ChangeRetentionDTO(false, 200)).getData();

            assertThat(changed).isEqualTo(new RetentionDTO("audit-log", false, 200, 184, true, 5));
            InOrder order = inOrder(repository, events);
            order.verify(repository).findForUpdate(History.AUDIT_LOG);
            order.verify(repository).save(saved.capture());
            order.verify(events).fire(new RetentionChanged("audit-log", List.of(
                    new FieldChange("deletesOld", true, false), new FieldChange("keepForDays", 365, 200))));
            assertThat(saved.getValue()).isEqualTo(new RetentionRule(History.AUDIT_LOG, false, 200, 4));
        }

        @Test
        @DisplayName("only what comes, and starts from the settings the first time")
        void first() {
            when(repository.findForUpdate(History.AUDIT_LOG)).thenReturn(Optional.empty());

            assertThat(useCase.change("audit-log", new ChangeRetentionDTO(false, null)).getData())
                    .isEqualTo(new RetentionDTO("audit-log", false, 730, 184, true, 1));
        }

        @Test
        @DisplayName("nothing, and tells nobody, when it is so already")
        void same() {
            when(repository.findForUpdate(History.AUDIT_LOG)).thenReturn(Optional.of(CHOSEN));

            assertThat(useCase.change("audit-log", new ChangeRetentionDTO(true, 365)).getData().version()).isEqualTo(4);

            verify(repository, never()).save(any());
            verifyNoInteractions(events);
        }

        @ParameterizedTest
        @EnumSource(value = History.class, names = {"ACCESS_RECORDS", "AUDIT_LOG", "REQUEST_LOG"})
        @DisplayName("no log to less than six months")
        void logTooShort(History log) {
            when(repository.findForUpdate(log)).thenReturn(Optional.empty());

            assertThat(useCase.change(log.getValue(), new ChangeRetentionDTO(null, 183)))
                    .returns(400, Result::getStatus)
                    .extracting(Result::getFieldErrors, list(FieldError.class))
                    .containsExactly(new FieldError("keepForDays", "must be at least 184 for a log"));

            verify(repository, never()).save(any());
            verifyNoInteractions(events);
        }

        @ParameterizedTest
        @EnumSource(value = History.class, names = {"JOB_RUNS", "INBOX", "OUTBOX", "DEAD_LETTERS"})
        @DisplayName("what is no log to a day")
        void shortHistory(History history) {
            when(repository.findForUpdate(history)).thenReturn(Optional.empty());

            assertThat(useCase.change(history.getValue(), new ChangeRetentionDTO(null, 1)).getData())
                    .returns(1, RetentionDTO::keepForDays);
        }
    }

    @Nested
    @DisplayName("resets")
    class Resets {

        @Test
        @DisplayName("a history to the settings, and tells the others")
        void customized() {
            when(repository.findForUpdate(History.AUDIT_LOG)).thenReturn(Optional.of(CHOSEN));

            assertThat(useCase.reset("audit-log").getData())
                    .isEqualTo(new RetentionDTO("audit-log", true, 730, 184, false, 0));

            InOrder order = inOrder(repository, events);
            order.verify(repository).findForUpdate(History.AUDIT_LOG);
            order.verify(repository).delete(History.AUDIT_LOG);
            order.verify(events).fire(
                    new RetentionChanged("audit-log", List.of(new FieldChange("keepForDays", 365, 730))));
        }

        @Test
        @DisplayName("nothing that already is as the settings say")
        void notCustomized() {
            when(repository.findForUpdate(History.AUDIT_LOG)).thenReturn(Optional.empty());

            assertThat(useCase.reset("audit-log").getData().keepForDays()).isEqualTo(CONFIGURED.keepForDays());

            verify(repository, never()).delete(any());
            verifyNoInteractions(events);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"cooking", "AUDIT_LOG", ""})
    @DisplayName("knows no other history")
    void unknown(String name) {
        assertThat(List.of(useCase.findByName(name), useCase.change(name, new ChangeRetentionDTO(true, 365)),
                useCase.reset(name))).allSatisfy(result -> assertThat(result).returns(404, Result::getStatus));

        verifyNoInteractions(repository, events);
    }
}
