package org.janus.modules.retention.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.retention.application.dto.ChangeRetentionDTO;
import org.janus.modules.retention.application.dto.RetentionDTO;
import org.janus.modules.retention.domain.RetentionRule;
import org.janus.modules.retention.domain.event.RetentionChanged;
import org.janus.modules.retention.port.in.IManageRetentionUseCase;
import org.janus.modules.retention.port.out.RetentionRuleRepository;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.retention.History;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

import static java.util.Objects.requireNonNullElse;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageRetentionUseCase implements IManageRetentionUseCase {

    private final RetentionRuleRepository repository;
    private final RetentionRules rules;
    private final ChangeFinder changes;
    private final Event<DomainEvent> events;

    @Override
    public List<RetentionDTO> findAll() {
        return Stream.of(History.values()).map(rules::current).map(this::dtoOf).toList();
    }

    @Override
    public Result<RetentionDTO> findByName(String history) {
        return ifKnown(history, known -> Result.ok(dtoOf(rules.current(known))));
    }

    @Override
    @ResultTransaction
    public Result<RetentionDTO> change(String history, ChangeRetentionDTO change) {
        return ifKnown(history, known -> {
            RetentionRule before = repository.findForUpdate(known).map(rules::raised)
                    .orElseGet(() -> rules.settingsOf(known));
            RetentionRule after = before.toBuilder()
                    .deletesOld(requireNonNullElse(change.deletesOld(), before.deletesOld()))
                    .keepForDays(requireNonNullElse(change.keepForDays(), before.keepForDays()))
                    .build();
            int minimum = rules.minimumDaysOf(known);
            if (after.keepForDays() < minimum) {
                return Result.invalid("Too short",
                        List.of(new FieldError("keepForDays", "must be at least " + minimum + " for a log")));
            }
            return Result.ok(dtoOf(after.equals(before) ? before : tell(before, repository.save(after))));
        });
    }

    @Override
    @ResultTransaction
    public Result<RetentionDTO> reset(String history) {
        return ifKnown(history, known -> {
            RetentionRule settings = rules.settingsOf(known);
            repository.findForUpdate(known).ifPresent(chosen -> {
                repository.delete(known);
                tell(chosen, settings);
            });
            return Result.ok(dtoOf(settings));
        });
    }

    private RetentionRule tell(RetentionRule before, RetentionRule after) {
        events.fire(new RetentionChanged(after.history().getValue(), changes.between(before, after)));
        return after;
    }

    private RetentionDTO dtoOf(RetentionRule rule) {
        return new RetentionDTO(rule.history().getValue(), rule.deletesOld(), rule.keepForDays(),
                rules.minimumDaysOf(rule.history()), rule.comesFromOperator(), rule.version());
    }

    private static Result<RetentionDTO> ifKnown(String name, Function<History, Result<RetentionDTO>> work) {
        return EnumValue.find(History.class, name).map(work)
                .orElseGet(() -> Result.notFound("There is no history called " + name));
    }
}
