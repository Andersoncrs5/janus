package org.janus.modules.reliability.application.service.deadletter;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.reliability.port.out.DeadLetterRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.domain.validations.Texts;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class DeadLetterKeeper implements DeadLetters {

    private final DeadLetterRepository repository;

    @Override
    @ResultTransaction
    public void keep(DeadLetter letter) {
        repository.insert(letter);
        log.error("Gave up {} {} of the queue {}, which waits for an operator at /v1/dead-letter/{}: {}",
                Texts.forLog(letter.type()), Texts.forLog(letter.subject()), letter.queue(), letter.id(),
                Texts.forLog(letter.reason()));
    }
}
