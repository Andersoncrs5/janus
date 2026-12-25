package org.janus.modules.reliability.application.service.deadletter;

import io.quarkus.arc.All;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import org.janus.modules.reliability.application.dto.deadletter.DeadLetterDTO;
import org.janus.modules.reliability.application.dto.deadletter.DeadLetterFilterDTO;
import org.janus.modules.reliability.domain.event.DeadLetterDiscarded;
import org.janus.modules.reliability.domain.event.DeadLetterResent;
import org.janus.modules.reliability.port.in.deadletter.IManageDeadLettersUseCase;
import org.janus.modules.reliability.port.out.DeadLetterRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetterQueue;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@ApplicationScoped
public class ManageDeadLettersUseCase implements IManageDeadLettersUseCase {

    private final DeadLetterRepository repository;
    private final Map<String, DeadLetterQueue> queues;
    private final Event<DomainEvent> events;

    @Inject
    public ManageDeadLettersUseCase(
            DeadLetterRepository repository,
            @All List<DeadLetterQueue> queues,
            Event<DomainEvent> events
    ) {
        this.repository = repository;
        this.queues = queues.stream().collect(Collectors.toMap(DeadLetterQueue::name, Function.identity()));
        this.events = events;
    }

    @Override
    public Page<DeadLetter> findAll(DeadLetterFilterDTO filter) {
        return repository.findAll(filter);
    }

    @Override
    public Result<DeadLetterDTO> findById(UUID id) {
        return repository.findById(id)
                .map(letter -> isOpen(letter) ? DeadLetterDTO.of(letter) : DeadLetterDTO.withoutPayload(letter))
                .map(Result::ok)
                .orElseGet(ManageDeadLettersUseCase::notFound);
    }

    @Override
    @ResultTransaction
    public Result<Void> resend(UUID id, Caller operator) {
        DeadLetter letter = repository.findForUpdate(id).orElse(null);
        if (letter == null) {
            return notFound();
        }
        DeadLetterQueue queue = queues.get(letter.queue());
        if (queue == null) {
            return Result.conflict("There is no queue " + letter.queue() + " anymore");
        }
        return queue.resend(letter, operator)
                .onSuccess(_ -> events.fire(new DeadLetterResent(id, letter.queue(), letter.type())));
    }

    @Override
    @ResultTransaction
    public Result<Void> discard(UUID id) {
        DeadLetter letter = repository.findForUpdate(id).orElse(null);
        if (letter == null) {
            return notFound();
        }
        events.fire(new DeadLetterDiscarded(id, letter.queue(), letter.type()));
        return Result.ok();
    }

    private boolean isOpen(DeadLetter letter) {
        DeadLetterQueue queue = queues.get(letter.queue());
        return queue != null && !queue.hasSecrets();
    }

    private static <T> Result<T> notFound() {
        return Result.notFound("Dead letter not found");
    }
}
