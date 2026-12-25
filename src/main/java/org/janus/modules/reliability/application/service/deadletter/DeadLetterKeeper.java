package org.janus.modules.reliability.application.service.deadletter;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.reliability.port.out.DeadLetterRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetters;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class DeadLetterKeeper implements DeadLetters {

    private final DeadLetterRepository repository;

    @Override
    @Transactional
    public void keep(DeadLetter letter) {
        repository.insert(letter);
        log.error("Gave up {} {} of the queue {}, which waits for an operator at /v1/dead-letter/{}: {}",
                letter.type(), letter.subject(), letter.queue(), letter.id(), letter.reason());
    }
}
