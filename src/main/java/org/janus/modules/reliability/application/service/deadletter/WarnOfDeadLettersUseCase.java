package org.janus.modules.reliability.application.service.deadletter;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.event.DeadLettersFound;
import org.janus.modules.reliability.port.in.deadletter.IWarnOfDeadLettersUseCase;
import org.janus.modules.reliability.port.out.DeadLetterRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.DeadLetterWarningProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@ApplicationScoped
@RequiredArgsConstructor
public class WarnOfDeadLettersUseCase implements IWarnOfDeadLettersUseCase {

    private static final String LOCK = "janus.dead-letter-warnings";

    private final AdvisoryLock lock;
    private final DeadLetterRepository repository;
    private final DeadLetterWarningProperties properties;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @Override
    @ResultTransaction
    public void execute() {
        if (!properties.enabled() || !lock.tryAcquire(LOCK)) {
            return;
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime tooSoon = now.minus(properties.atMostEvery());
        if (repository.findLastWarning().filter(last -> last.isAfter(tooSoon)).isPresent()) {
            return;
        }
        Map<String, Long> news = repository.markWarned(now);
        if (!news.isEmpty()) {
            long howMany = news.values().stream().mapToLong(Long::longValue).sum();
            events.fire(new DeadLettersFound(howMany, List.copyOf(news.keySet())));
        }
    }
}
